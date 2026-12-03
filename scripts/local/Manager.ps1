#Requires -Version 7.0
param([switch]$FrontendOnly,[string]$ProjectRoot,[string]$RuntimeDirectory,[switch]$VerifyOnly,[switch]$MigrateDatabase)
# Launcher-only schema. Worktree sessions and DB tests use mypetlog_integration, so their migrations never reach this DB.
# Only PrepareRuntime (-MigrateDatabase) applies Flyway here, after a backup; normal start keeps Flyway off and validate on.
$launcherDatabase='mypetlog_launcher'
$ErrorActionPreference='Stop'
$repo=if($ProjectRoot){[IO.Path]::GetFullPath($ProjectRoot)}else{[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))}
$launcher=Join-Path $repo '.tools/local-launcher'
$stateFile=Join-Path $launcher 'state.json'
$stopFile=Join-Path $launcher 'stop.request'
$mutex=[Threading.Mutex]::new($false,'Local\MyPetLogLocalManager')
$acquired=$false
$owned=[Collections.Generic.List[Diagnostics.Process]]::new()
$buildId=0
$databaseProcess=$null
$mysqlBin=$null
$instance=Join-Path $repo '.tools/local-data/mysql'
$run=Join-Path $launcher ('logs/'+[DateTime]::Now.ToString('yyyyMMdd-HHmmss-fff'))
$state=[ordered]@{phase='starting';message='실행 환경 확인 중';mode=if($FrontendOnly){'frontend'}else{'local'};controller=$PID;api='대기';admin='대기';frontend='대기';releaseId='';validated=$false;logs=$run;updated=''}
function Save-State([string]$phase,[string]$message){
    $state.phase=$phase;$state.message=$message;$state.updated=[DateTime]::Now.ToString('yyyy-MM-dd HH:mm:ss')
    $temp=Join-Path $launcher 'state.tmp'
    $state | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath $temp -Encoding utf8
    Move-Item -LiteralPath $temp -Destination $stateFile -Force
}
function Assert-NotStopped {if(Test-Path -LiteralPath $stopFile){throw [OperationCanceledException]::new('Stopped by user')}}
function Start-Owned([string]$name,[string]$file,[string[]]$arguments,[string]$directory){
    $quoted=foreach($argument in $arguments){if($argument.Contains('"')){throw 'Unexpected quote in process argument'};'"'+$argument+'"'}
    $process=Start-Process -FilePath $file -ArgumentList ($quoted -join ' ') -WorkingDirectory $directory -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $run "$name.out.log") -RedirectStandardError (Join-Path $run "$name.err.log")
    $owned.Add($process);return $process
}
function Wait-Child([Diagnostics.Process]$process,[int]$seconds){
    $deadline=[DateTime]::UtcNow.AddSeconds($seconds)
    while(-not $process.HasExited){Assert-NotStopped;if([DateTime]::UtcNow -gt $deadline){throw 'Process timed out'};Start-Sleep -Milliseconds 300}
    $process.WaitForExit();$process.Refresh()
    if($process.ExitCode -ne 0){throw 'Build failed. See local logs.'}
}
function Http-Ready([string]$url){
    $handler=[Net.Http.HttpClientHandler]::new();$handler.UseProxy=$false
    $client=[Net.Http.HttpClient]::new($handler);$client.Timeout=[TimeSpan]::FromSeconds(2)
    try{$response=$client.GetAsync($url).GetAwaiter().GetResult();$ready=[int]$response.StatusCode -eq 200;$response.Dispose();return $ready}catch{return $false}finally{$client.Dispose()}
}
try{
    try{$acquired=$mutex.WaitOne(0)}catch [Threading.AbandonedMutexException]{$acquired=$true}
    if(-not $acquired){exit 0}
    New-Item -ItemType Directory -Path $run -Force | Out-Null
    if(Test-Path -LiteralPath $stopFile){Remove-Item -LiteralPath $stopFile}
    Save-State 'starting' '실행 환경 확인 중'
    . (Join-Path $PSScriptRoot 'RuntimeManifest.ps1')
    if(-not $RuntimeDirectory){$active=Get-Content (Join-Path $launcher 'active.json') -Raw|ConvertFrom-Json;$RuntimeDirectory=Join-Path $launcher ('releases/'+$active.releaseId)}
    $runtime=Read-LocalRuntime $launcher (Split-Path $RuntimeDirectory -Leaf)
    $RuntimeDirectory=$runtime.directory
    $state.releaseId=$runtime.manifest.releaseId
    $java=$runtime.manifest.java
    $node=Join-Path $RuntimeDirectory 'node.exe'
    $front=Join-Path $RuntimeDirectory 'frontend'
    foreach($path in @($java,$node,(Join-Path $front 'index.html'))){if(-not(Test-Path -LiteralPath $path)){throw 'Prepared local runtime is missing. Run PrepareRuntime.ps1.'}}
    $ports=if($FrontendOnly){@(5173)}else{@(5173,8081,8082)}
    if(-not $FrontendOnly){$ports+=13306,8090}
    $listeners=[Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()
    foreach($port in $ports){if(@($listeners|Where-Object Port -eq $port).Count){throw "Port $port is already in use. Existing service preserved."}}
    Get-ChildItem Env: | Where-Object {$_.Name -match '^(SPRING_|COM_MYPETLOG_|MYPETLOG_|VITE_)' -or $_.Name -in @('JAVA_TOOL_OPTIONS','JDK_JAVA_OPTIONS','_JAVA_OPTIONS')} | ForEach-Object {Remove-Item -LiteralPath ('Env:'+$_.Name)}
    $env:JAVA_HOME=Split-Path (Split-Path $java -Parent) -Parent;$env:PATH=(Split-Path $node -Parent)+';'+(Split-Path $java -Parent)+';'+$env:PATH

    if(-not $FrontendOnly){
        $config=Join-Path $repo '.tools/local-data/application.local.properties'
        if(-not(Test-Path -LiteralPath $config)){throw 'Local backend configuration missing'}
        Save-State 'starting' '전용 로컬 DB 시작 중 (기존 데이터 유지)'
        $mysqlBin=(Get-Content (Join-Path $repo '.tools/mysql.local.json') -Raw | ConvertFrom-Json).bin
        $ini=Get-Content (Join-Path $instance 'my.ini') -Raw
        if($ini -notmatch '(?m)^port\s*=\s*13306\s*$' -or $ini -notmatch '(?m)^bind-address\s*=\s*127\.0\.0\.1\s*$'){throw 'Unexpected dedicated local DB configuration'}
        $databaseProcess=Start-Owned 'database' (Join-Path $mysqlBin 'mysqld.exe') @("--defaults-file=$instance/my.ini") $repo
        $dbDeadline=[DateTime]::UtcNow.AddSeconds(40)
        do{Assert-NotStopped;if($databaseProcess.HasExited){throw 'Local DB exited'};$probe=Start-Owned 'database-ping' (Join-Path $mysqlBin 'mysqladmin.exe') @("--defaults-file=$instance/control-client.cnf",'ping','--silent') $repo;$probe.WaitForExit(3000)|Out-Null;$probe.Refresh();if($probe.HasExited){$null=$owned.Remove($probe)};if($probe.HasExited -and $probe.ExitCode -eq 0){break};if([DateTime]::UtcNow -gt $dbDeadline){throw 'Local DB startup timeout'};Start-Sleep 1}while($true)
        $credentials=Get-Content (Join-Path $instance 'credentials.local.json') -Raw | ConvertFrom-Json
        if($MigrateDatabase){
            Save-State 'starting' '실행기 DB 백업 중'
            $backupDir=Join-Path $repo ('.tools/local-data/backups/launcher-'+[DateTime]::Now.ToString('yyyyMMdd-HHmmss'))
            New-Item -ItemType Directory -Path $backupDir -Force|Out-Null
            $dump=Start-Process -FilePath (Join-Path $mysqlBin 'mysqldump.exe') -ArgumentList "`"--defaults-file=$instance/admin-client.cnf`" --single-transaction --routines --databases $launcherDatabase" -WindowStyle Hidden -PassThru -Wait -RedirectStandardOutput (Join-Path $backupDir "$launcherDatabase.sql") -RedirectStandardError (Join-Path $run 'backup.err.log')
            if($dump.ExitCode -ne 0){throw 'Launcher DB backup failed. Migration skipped.'}
        }
        $env:SPRING_DATASOURCE_URL="jdbc:mysql://127.0.0.1:13306/$launcherDatabase"
        $env:SPRING_DATASOURCE_USERNAME='mypetlog_test';$env:SPRING_DATASOURCE_PASSWORD=$credentials.app
        $env:COM_MYPETLOG_FRONT_URL='http://localhost:5173'
        $null=Start-Owned 'storage' $java @((Join-Path $PSScriptRoot 'LocalStorage.java'),(Join-Path $repo '.tools/local-data/storage')) $repo
        foreach($entry in @(@('api','mypetlog-api','8081'),@('admin','mypetlog-admin','8082'))){
            $jar=Join-Path $RuntimeDirectory ($entry[0]+'.jar')
            if(-not(Test-Path -LiteralPath $jar)){throw 'Prepared executable JAR missing'}
            $profile='local'
            $env:MYPETLOG_LOCAL_CONFIG=$config.Replace('\','/')
            # Flyway runs only in the API during -MigrateDatabase; admin starts after the API (and its migration) is ready.
            $flyway=if($MigrateDatabase -and $entry[0] -eq 'api'){'true'}else{'false'}
            $null=Start-Owned $entry[0] $java @('-jar',$jar,"--spring.profiles.active=$profile",'--server.address=127.0.0.1',"--server.port=$($entry[2])",'--spring.jpa.hibernate.ddl-auto=validate',"--spring.flyway.enabled=$flyway") $repo
            if($MigrateDatabase -and $entry[0] -eq 'api'){
                Save-State 'starting' '실행기 DB 마이그레이션 중'
                $migrationDeadline=[DateTime]::UtcNow.AddSeconds(180)
                while(-not(Http-Ready 'http://127.0.0.1:8081/v3/api-docs')){
                    Assert-NotStopped
                    foreach($process in $owned){if($process.StartInfo.FileName -notlike '*mysqladmin*' -and $process.HasExited){throw 'A managed server exited during migration. See local logs.'}}
                    if([DateTime]::UtcNow -gt $migrationDeadline){throw 'Launcher DB migration timeout'}
                    Start-Sleep -Milliseconds 600
                }
            }
        }
    }else{$state.api='미실행';$state.admin='미실행'}
    $env:VITE_API_SERVER_HOST='http://localhost:8081'
    $env:VITE_TOSS_CLIENTKEY='';$env:VITE_TOSS_CUSTOMERKEY=''
    $env:VITE_LOCAL_SERVICES='true'
    $null=Start-Owned 'frontend' $node @((Join-Path $PSScriptRoot 'ServeFrontend.mjs'),$front) $RuntimeDirectory
    Save-State 'starting' '서버 기동 확인 중'
    $deadline=[DateTime]::UtcNow.AddSeconds(150)
    do{
        Assert-NotStopped
        foreach($process in $owned){if($process.Id -ne $buildId -and $process.StartInfo.FileName -notlike '*mysqladmin*' -and $process.HasExited){throw 'A managed server exited. See local logs.'}}
        $frontReady=Http-Ready 'http://127.0.0.1:5173/'
        $apiReady=$FrontendOnly -or (Http-Ready 'http://127.0.0.1:8081/v3/api-docs')
        $adminReady=$FrontendOnly -or (Http-Ready 'http://127.0.0.1:8082/login')
        $state.frontend=if($frontReady){'실행 중'}else{'준비 중'}
        if(-not $FrontendOnly){$state.api=if($apiReady){'실행 중'}else{'준비 중'};$state.admin=if($adminReady){'실행 중'}else{'준비 중'}}
        Save-State 'starting' '서버 기동 확인 중'
        $storageReady=$FrontendOnly -or (Http-Ready 'http://127.0.0.1:8090/health')
        if($frontReady -and $apiReady -and $adminReady -and $storageReady){break}
        if([DateTime]::UtcNow -gt $deadline){throw 'Server readiness timeout. Check local DB/configuration and logs.'}
        Start-Sleep -Milliseconds 600
    }while($true)
    $state.validated=$true
    Save-State 'running' ('실행 중 — 고정 실행본 '+$state.releaseId)
    while(-not $VerifyOnly -and -not(Test-Path -LiteralPath $stopFile)){
        foreach($process in $owned){if($process.Id -ne $buildId -and $process.StartInfo.FileName -notlike '*mysqladmin*' -and $process.HasExited){throw 'A managed server exited. See local logs.'}}
        Start-Sleep -Milliseconds 500
    }
    Save-State 'stopping' '이 실행기가 시작한 서버를 종료하는 중'
}catch{
    if($acquired){
        if($_.Exception -is [OperationCanceledException]){$state.phase='stopping';$state.message='종료 요청을 처리합니다'}
        else{$state.phase='failed';$state.message='실행 실패 — '+$_.Exception.Message;$_ | Out-String | Set-Content (Join-Path $run 'launcher-error.log') -Encoding utf8}
    }
}finally{
    if($acquired){
        foreach($process in $owned){try{if($process -ne $databaseProcess -and -not $process.HasExited){$process.Kill($true);$null=$process.WaitForExit(10000)}}catch{}}
        if($databaseProcess -and -not $databaseProcess.HasExited){
            $shutdown=Start-Process -FilePath (Join-Path $mysqlBin 'mysqladmin.exe') -ArgumentList ('"--defaults-file='+$instance+'/control-client.cnf" shutdown') -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $run 'database-stop.out.log') -RedirectStandardError (Join-Path $run 'database-stop.err.log')
            $shutdown.WaitForExit(10000)|Out-Null
            if(-not $databaseProcess.WaitForExit(30000)){$state.phase='failed';$state.message='로컬 DB 종료 확인이 필요합니다. 로그를 확인해 주세요.'}
        }
        $state.api='미실행';$state.admin='미실행';$state.frontend='미실행'
        if($state.phase -eq 'failed'){Save-State 'failed' $state.message}else{Save-State 'stopped' '서버가 종료되었습니다'}
        if(Test-Path -LiteralPath $stopFile){Remove-Item -LiteralPath $stopFile}
        $mutex.ReleaseMutex()
    }
    $mutex.Dispose()
}

