#Requires -Version 7.0
[CmdletBinding()]
param([switch]$ImportExistingBackend,[switch]$UseSharedFrontendDependencies,[switch]$Offline,[switch]$FrontendOnly)
$ErrorActionPreference='Stop'
$repo=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$launcher=Join-Path $repo '.tools/local-launcher'
. (Join-Path $PSScriptRoot 'RuntimeManifest.ps1')
if(@([Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()|Where-Object Port -in @(5173,8081,8082,8090,13306)).Count){throw 'Stop the local app and DB tests before validating a runtime update. Existing processes are preserved.'}
$mutex=[Threading.Mutex]::new($false,'Local\MyPetLogRuntimePreparation');$acquired=$false
try {
    try{$acquired=$mutex.WaitOne(0)}catch [Threading.AbandonedMutexException]{$acquired=$true}
    if(-not $acquired){throw 'Another runtime preparation is running.'}
    $id=[DateTime]::Now.ToString('yyyyMMdd-HHmmss-fff')
    $work=Join-Path $launcher ('build-work/'+$id)
    $release=Join-Path $launcher ('releases/'+$id)
    New-Item -ItemType Directory -Path $work,$release -Force|Out-Null
    $tools=Get-Content (Join-Path $repo '.tools/toolchain.local.json') -Raw|ConvertFrom-Json
    $node=Join-Path $tools.node 'node.exe';$java=Join-Path $tools.java 'bin/java.exe'
    # Copy source once. Build/clean/native outputs from other sessions cannot change this tree.
    Push-Location $repo
    try{$files=@(& git -c core.quotepath=false ls-files --cached --others --exclude-standard -- mypetlog-main mypetlog_customer-main);if($LASTEXITCODE -ne 0){throw 'Source inventory failed.'};$head=(& git rev-parse HEAD)}finally{Pop-Location}
    foreach($file in $files){
        $destination=Join-Path $work $file
        New-Item -ItemType Directory -Path (Split-Path $destination -Parent) -Force|Out-Null
        Copy-Item -LiteralPath (Join-Path $repo $file) -Destination $destination
    }
    $backend=Join-Path $work 'mypetlog-main';$front=Join-Path $work 'mypetlog_customer-main'
    if(-not $ImportExistingBackend -and -not $FrontendOnly){
        $oldJava=$env:JAVA_HOME;$oldGradle=$env:GRADLE_USER_HOME
        try {
            $env:JAVA_HOME=$tools.java;$env:GRADLE_USER_HOME=Join-Path $launcher 'build-cache/gradle'
            $arguments=@('-classpath',(Join-Path $backend 'gradle/wrapper/gradle-wrapper.jar'),'org.gradle.wrapper.GradleWrapperMain','-p',$backend,'--no-daemon','--console=plain',':mypetlog-api:bootJar',':mypetlog-admin:bootJar')
            if($Offline){$arguments+='--offline'}
            & $java @arguments *> (Join-Path $work 'backend.log')
            if($LASTEXITCODE -ne 0){throw "Backend update failed. Previous runtime retained. Log: $work/backend.log"}
        } finally {$env:JAVA_HOME=$oldJava;$env:GRADLE_USER_HOME=$oldGradle}
    } else {$backend=Join-Path $repo 'mypetlog-main'}
    foreach($app in $(if($FrontendOnly){@()}else{@('api','admin')})){
        $jar=Get-ChildItem (Join-Path $backend "mypetlog-$app/build/libs") -Filter '*.jar'|Where-Object Name -notlike '*-plain.jar'|Sort-Object LastWriteTime -Descending|Select-Object -First 1
        if(-not $jar){throw 'Executable backend artifact missing. Previous runtime retained.'}
        Copy-Item -LiteralPath $jar.FullName -Destination (Join-Path $release "$app.jar")
    }
    if($UseSharedFrontendDependencies){
        # Recovery path only: dependencies are read during build, never during normal startup.
        New-Item -ItemType Junction -Path (Join-Path $front 'node_modules') -Target (Join-Path $repo 'mypetlog_customer-main/node_modules')|Out-Null
    } else {
        $npm=Join-Path $tools.node 'node_modules/npm/bin/npm-cli.js'
        $oldPath=$env:PATH
        Push-Location $front
        try {
            $env:PATH=$tools.node+';'+$env:PATH
            & $node $npm ci --ignore-scripts --cache (Join-Path $launcher 'build-cache/npm') *> (Join-Path $work 'npm.log')
            if($LASTEXITCODE -ne 0){throw "Frontend dependency preparation failed. Previous runtime retained. Log: $work/npm.log"}
        }finally{$env:PATH=$oldPath;Pop-Location}
    }
    & $node (Join-Path $PSScriptRoot 'BuildRuntimeFrontend.mjs') $front (Join-Path $release 'frontend') *> (Join-Path $work 'frontend.log')
    if($LASTEXITCODE -ne 0){throw "Frontend update failed. Previous runtime retained. Log: $work/frontend.log"}
    Copy-Item -LiteralPath $node -Destination (Join-Path $release 'node.exe')
    Copy-Item -LiteralPath $PSScriptRoot -Destination (Join-Path $release 'support') -Recurse
    $entries=@(Get-ChildItem $release -File -Recurse|ForEach-Object {@{path=[IO.Path]::GetRelativePath($release,$_.FullName).Replace('\','/');sha256=(Get-FileHash $_.FullName -Algorithm SHA256).Hash}})
    @{releaseId=$id;java=$java;sourceHead=$head;backendSource=if($ImportExistingBackend){'Imported existing executable JARs; source revision unverified'}else{'Built from copied working tree'};sharedDependenciesDuringBuild=[bool]$UseSharedFrontendDependencies;files=$entries}|ConvertTo-Json -Depth 5|Set-Content (Join-Path $release 'manifest.json')
    $null=Read-LocalRuntime $launcher $id
    Write-Output "Candidate $id prepared. Checking local service startup and shutdown."
    & (Join-Path $release 'support/Manager.ps1') -ProjectRoot $repo -RuntimeDirectory $release -VerifyOnly -FrontendOnly:$FrontendOnly -MigrateDatabase:(-not $FrontendOnly)
    $state=Get-Content (Join-Path $launcher 'state.json') -Raw|ConvertFrom-Json
    if($state.releaseId -ne $id -or -not $state.validated -or $state.phase -ne 'stopped'){throw "Candidate runtime failed validation. Previous runtime retained. Logs: $($state.logs)"}
    $previous=$null;$activeFile=Join-Path $launcher $(if($FrontendOnly){'frontend-active.json'}else{'active.json'})
    if(Test-Path $activeFile){$previous=(Get-Content $activeFile -Raw|ConvertFrom-Json).releaseId}
    @{releaseId=$id;previousReleaseId=$previous;activated=[DateTime]::Now.ToString('s')}|ConvertTo-Json|Set-Content (Join-Path $launcher 'active.tmp')
    [IO.File]::Move((Join-Path $launcher 'active.tmp'),$activeFile,$true)
    Write-Output "Validated local runtime activated: $id. Previous runtime preserved: $previous"
}finally{if($acquired){$mutex.ReleaseMutex()};$mutex.Dispose()}
