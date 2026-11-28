#Requires -Version 7.0
[CmdletBinding()]
param([string]$InstanceDirectory)
$ErrorActionPreference='Stop'
$repo=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$backend=Join-Path $repo 'mypetlog-main'
if(-not $InstanceDirectory){$InstanceDirectory=Join-Path $backend ('build/filesystem-tests/'+[DateTime]::Now.ToString('yyyyMMdd-HHmmss-fff'))}
$instance=[IO.Path]::GetFullPath($InstanceDirectory)
$allowed=[IO.Path]::GetFullPath((Join-Path $backend 'build'))+[IO.Path]::DirectorySeparatorChar
if(-not $instance.StartsWith($allowed,[StringComparison]::OrdinalIgnoreCase)){throw 'Only a disposable instance under backend build is allowed.'}
if(@([Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()|Where-Object Port -eq 13306).Count){throw 'Stop local servers before running DB tests. Development data is never reused.'}
if(-not(Test-Path -LiteralPath $instance)){& (Join-Path $repo 'scripts/verification/PrepareVerificationDb.ps1') -InstanceDirectory $instance -Offline}
$preparation=Get-Content (Join-Path $instance 'preparation.json') -Raw|ConvertFrom-Json
$tools=Get-Content (Join-Path $repo '.tools/toolchain.local.json') -Raw|ConvertFrom-Json
$mysql=Get-Content (Join-Path $repo '.tools/mysql.local.json') -Raw|ConvertFrom-Json
if($preparation.status -ne 'prepared' -or $preparation.version -ne $mysql.version){throw 'Test DB preparation/version mismatch.'}
$run=Join-Path $repo ('.tools/local-launcher/logs/storage-tests-'+[DateTime]::Now.ToString('yyyyMMdd-HHmmss-fff'))
$temp=Join-Path $run 'temp';New-Item -ItemType Directory -Path $temp -Force|Out-Null
$names=@(@(Get-ChildItem Env:|Where-Object {$_.Name -match '^(SPRING_|COM_MYPETLOG_|MYPETLOG_)'}|ForEach-Object Name)+@('SPRING_DATASOURCE_URL','SPRING_DATASOURCE_USERNAME','SPRING_DATASOURCE_PASSWORD','MYPETLOG_RUN_AUTH_TESTS','JAVA_HOME','GRADLE_USER_HOME','JAVA_TOOL_OPTIONS','JDK_JAVA_OPTIONS','_JAVA_OPTIONS','TEMP','TMP'))|Select-Object -Unique
$saved=@{};foreach($name in $names){$saved[$name]=[Environment]::GetEnvironmentVariable($name)}
$database=$null
try {
    foreach($name in $names){if($name -match '^(SPRING_|COM_MYPETLOG_|MYPETLOG_)' -or $name -in @('JAVA_TOOL_OPTIONS','JDK_JAVA_OPTIONS','_JAVA_OPTIONS')){[Environment]::SetEnvironmentVariable($name,$null)}}
    $database=Start-Process (Join-Path $mysql.bin 'mysqld.exe') -ArgumentList ('"--defaults-file='+$instance+'/my.ini"') -WindowStyle Hidden -PassThru
    $ready=$false
    for($i=0;$i -lt 40;$i++){
        if($database.HasExited){throw 'Test DB exited.'}
        & (Join-Path $mysql.bin 'mysqladmin.exe') "--defaults-file=$instance/control-client.cnf" ping --silent *> $null
        if($LASTEXITCODE -eq 0){$ready=$true;break};Start-Sleep -Seconds 1
    }
    if(-not $ready){throw 'Test DB startup timeout.'}
    $credentials=Get-Content (Join-Path $instance 'credentials.local.json') -Raw|ConvertFrom-Json
    $env:SPRING_DATASOURCE_URL='jdbc:mysql://127.0.0.1:13306/mypetlog_integration';$env:SPRING_DATASOURCE_USERNAME='mypetlog_test';$env:SPRING_DATASOURCE_PASSWORD=$credentials.app
    $env:MYPETLOG_RUN_AUTH_TESTS='true';$env:JAVA_HOME=$tools.java;$env:GRADLE_USER_HOME=Join-Path $backend '.gradle-user-home'
    $env:TEMP=$temp;$env:TMP=$temp;$env:JAVA_TOOL_OPTIONS='-Djava.io.tmpdir='+$temp.Replace('\','/')
    & (Join-Path $backend 'gradlew.bat') -p $backend --offline --no-daemon --console=plain --rerun-tasks :mypetlog-common-core:test --tests '*LocalObjectStorageTest' --tests '*LocalStorageConfigurationTest' --tests '*SettingsPropertiesTest' --tests '*RuntimeSettingsValidatorTest' :mypetlog-api:test --tests '*LocalFilesystemIntegrationTest' --tests 'com.mypetlog.mypetlogapi.file.FtpStorageIntegrationTest' --tests '*ShopProductFileSafetyTest' --tests '*ApiSettingsConfigurationTest' --tests '*ProfileIsolationTest' :mypetlog-admin:test --tests '*AdminPhotoUploadTest' --tests 'com.mypetlog.mypetlogadmin.global.file.AdminFtpStorageIntegrationTest' --tests '*AdminSettingsConfigurationTest' --tests '*AdminProfileIsolationTest' *> (Join-Path $run 'gradle.log')
    if($LASTEXITCODE -ne 0){throw "Storage tests failed. Inspect $run"}
    & (Join-Path $backend 'gradlew.bat') -p $backend --offline --no-daemon --console=plain :mypetlog-api:bootJar :mypetlog-admin:bootJar *> (Join-Path $run 'jars.log')
    if($LASTEXITCODE -ne 0){throw "Storage JAR build failed. Inspect $run"}
    $total=0;$failures=0;$skipped=0
    foreach($module in @('mypetlog-common-core','mypetlog-api','mypetlog-admin')){
        $reports=@(Get-ChildItem (Join-Path $backend "$module/build/test-results/test") -Filter 'TEST-*.xml')
        $destination=Join-Path $run $module;New-Item -ItemType Directory -Path $destination|Out-Null
        foreach($report in $reports){Copy-Item -LiteralPath $report.FullName -Destination $destination;[xml]$xml=Get-Content $report.FullName -Raw;$total += [int]$xml.testsuite.tests;$failures += [int]$xml.testsuite.failures+[int]$xml.testsuite.errors;$skipped += [int]$xml.testsuite.skipped}
    }
    if($total -eq 0 -or $failures -gt 0 -or $skipped -gt 0){throw 'Storage test report contains failures, skipped tests or no tests.'}
    @{status='passed';tests=$total;failures=$failures;skipped=$skipped;instance=$instance}|ConvertTo-Json|Set-Content (Join-Path $run 'summary.json')
    Write-Output "Storage tests passed: $total tests. Reports: $run"
} finally {
    try {
        if($database -and -not $database.HasExited){
            & (Join-Path $mysql.bin 'mysqladmin.exe') "--defaults-file=$instance/control-client.cnf" shutdown *> (Join-Path $run 'shutdown.log')
            if(-not $database.WaitForExit(30000)){throw 'Test DB shutdown was not confirmed.'}
        }
    } finally {foreach($name in $names){[Environment]::SetEnvironmentVariable($name,$saved[$name])}}
}
