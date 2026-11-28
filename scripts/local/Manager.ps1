#Requires -Version 7.0
param([switch]$FrontendOnly)
$ErrorActionPreference='Stop'
$repo=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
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
$state=[ordered]@{phase='starting';message='실행 환경 확인 중';mode=if($FrontendOnly){'frontend'}else{'local'};controller=$PID;api='대기';admin='대기';frontend='대기';logs=$run;updated=''}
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
    $tools=Get-Content (Join-Path $repo '.tools/toolchain.local.json') -Raw | ConvertFrom-Json
    $java=Join-Path $tools.java 'bin/java.exe';$node=Join-Path $tools.node 'node.exe'
    $backend=Join-Path $repo 'mypetlog-main';$front=Join-Path $repo 'mypetlog_customer-main'
    foreach($path in @($java,$node,(Join-Path $front 'node_modules/vite/bin/vite.js'))){if(-not(Test-Path -LiteralPath $path)){throw 'Required local tool or npm dependencies missing'}}
    $ports=if($FrontendOnly){@(5173)}else{@(5173,8081,8082)}
    if(-not $FrontendOnly){$ports+=13306,8090}
    $listeners=[Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()
    foreach($port in $ports){if(@($listeners|Where-Object Port -eq $port).Count){throw "Port $port is already in use. Existing service preserved."}}
    Get-ChildItem Env: | Where-Object {$_.Name -match '^(SPRING_|COM_MYPETLOG_|MYPETLOG_|VITE_)' -or $_.Name -in @('JAVA_TOOL_OPTIONS','JDK_JAVA_OPTIONS','_JAVA_OPTIONS')} | ForEach-Object {Remove-Item -LiteralPath ('Env:'+$_.Name)}
    $env:JAVA_HOME=$tools.java;$env:PATH=$tools.node+';'+(Join-Path $tools.java 'bin')+';'+$env:PATH
    $env:GRADLE_USER_HOME=Join-Path $backend '.gradle-user-home'
    if(-not $FrontendOnly){
        $config=Join-Path $repo '.tools/local-data/application.local.properties'
        if(-not(Test-Path -LiteralPath $config)){throw 'Local backend configuration missing'}
        Save-State 'building' 'API와 어드민 빌드 중 (첫 실행은 시간이 걸릴 수 있습니다)'
        $build=Start-Owned 'build' $java @('-classpath',(Join-Path $backend 'gradle/wrapper/gradle-wrapper.jar'),'org.gradle.wrapper.GradleWrapperMain','-p',$backend,'--no-daemon','--offline','--console=plain',':mypetlog-api:bootJar',':mypetlog-admin:bootJar') $repo
        $buildId=$build.Id
        Wait-Child $build 600
        Assert-NotStopped
        Save-State 'starting' '전용 로컬 DB 시작 중 (기존 데이터 유지)'
        $mysqlBin=(Get-Content (Join-Path $repo '.tools/mysql.local.json') -Raw | ConvertFrom-Json).bin
        $ini=Get-Content (Join-Path $instance 'my.ini') -Raw
        if($ini -notmatch '(?m)^port\s*=\s*13306\s*$' -or $ini -notmatch '(?m)^bind-address\s*=\s*127\.0\.0\.1\s*$'){throw 'Unexpected dedicated local DB configuration'}
        $databaseProcess=Start-Owned 'database' (Join-Path $mysqlBin 'mysqld.exe') @("--defaults-file=$instance/my.ini") $repo
        $dbDeadline=[DateTime]::UtcNow.AddSeconds(40)
        do{Assert-NotStopped;if($databaseProcess.HasExited){throw 'Local DB exited'};$probe=Start-Owned 'database-ping' (Join-Path $mysqlBin 'mysqladmin.exe') @("--defaults-file=$instance/control-client.cnf",'ping','--silent') $repo;$probe.WaitForExit(3000)|Out-Null;$probe.Refresh();if($probe.HasExited){$null=$owned.Remove($probe)};if($probe.HasExited -and $probe.ExitCode -eq 0){break};if([DateTime]::UtcNow -gt $dbDeadline){throw 'Local DB startup timeout'};Start-Sleep 1}while($true)
        $credentials=Get-Content (Join-Path $instance 'credentials.local.json') -Raw | ConvertFrom-Json
        $env:SPRING_DATASOURCE_URL='jdbc:mysql://127.0.0.1:13306/mypetlog_integration'
        $env:SPRING_DATASOURCE_USERNAME='mypetlog_test';$env:SPRING_DATASOURCE_PASSWORD=$credentials.app
        $seed=Start-Process -FilePath (Join-Path $mysqlBin 'mysql.exe') -ArgumentList ('"--defaults-file='+$instance+'/app-client.cnf" --database=mypetlog_integration') -RedirectStandardInput (Join-Path $PSScriptRoot 'reference-data.sql') -RedirectStandardOutput (Join-Path $run 'reference-data.out.log') -RedirectStandardError (Join-Path $run 'reference-data.err.log') -WindowStyle Hidden -PassThru
        $seed.WaitForExit()
        if ($seed.ExitCode -ne 0) { throw 'Local reference data preparation failed. See local logs.' }
        & (Join-Path $PSScriptRoot 'MigrateLocalStorage.ps1') *> (Join-Path $run 'storage-migration.log')
        try { & (Join-Path $PSScriptRoot 'CopySeedAssets.ps1') -TargetRoot (Join-Path $repo '.tools/local-data/storage/uploads') -JavaHome $tools.java *> (Join-Path $run 'seed-assets.log') } catch { Write-Warning "Seed asset copy warning: $($_.Exception.Message)" }
        $env:COM_MYPETLOG_FRONT_URL='http://localhost:5173'
        $null=Start-Owned 'storage' $java @((Join-Path $PSScriptRoot 'LocalStorage.java'),(Join-Path $repo '.tools/local-data/storage')) $repo
        foreach($entry in @(@('api','mypetlog-api','8081'),@('admin','mypetlog-admin','8082'))){
            $jar=Get-ChildItem (Join-Path $backend "$($entry[1])/build/libs") -Filter '*.jar' | Where-Object Name -notlike '*-plain.jar' | Sort-Object LastWriteTime -Descending | Select-Object -First 1
            if(-not $jar){throw 'Executable JAR missing after build'}
            $profile='local'
            $env:MYPETLOG_LOCAL_CONFIG=$config.Replace('\','/')
            $null=Start-Owned $entry[0] $java @('-jar',$jar.FullName,"--spring.profiles.active=$profile",'--server.address=127.0.0.1',"--server.port=$($entry[2])",'--spring.jpa.hibernate.ddl-auto=validate') $repo
        }
    }else{$state.api='미실행';$state.admin='미실행'}
    $env:VITE_API_SERVER_HOST='http://localhost:8081'
    $env:VITE_TOSS_CLIENTKEY='';$env:VITE_TOSS_CUSTOMERKEY=''
    $env:VITE_LOCAL_SERVICES='true'
    $null=Start-Owned 'frontend' $node @((Join-Path $front 'node_modules/vite/bin/vite.js'),'--host','127.0.0.1','--port','5173','--strictPort') $front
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
    Save-State 'running' '실행 중 — 브라우저에서 확인할 수 있습니다'
    while(-not(Test-Path -LiteralPath $stopFile)){
        foreach($process in $owned){if($process.Id -ne $buildId -and $process.StartInfo.FileName -notlike '*mysqladmin*' -and $process.HasExited){throw 'A managed server exited. See local logs.'}}
        Start-Sleep -Milliseconds 500
    }
    Save-State 'stopping' '이 실행기가 시작한 서버를 종료하는 중'
}catch{
    if($acquired){
        if($_.Exception -is [OperationCanceledException]){$state.phase='stopping';$state.message='종료 요청을 처리합니다'}
        else{$state.phase='failed';$state.message='실행 실패 — 로그에서 DB·설정·포트 상태를 확인해 주세요';$_ | Out-String | Set-Content (Join-Path $run 'launcher-error.log') -Encoding utf8}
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

