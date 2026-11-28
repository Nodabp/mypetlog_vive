#Requires -Version 7.0
[CmdletBinding()]
param([switch]$Offline)
$ErrorActionPreference = 'Stop'
$repo = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$data = Join-Path $repo '.tools/local-data'
$instance = Join-Path $data 'mysql'
New-Item -ItemType Directory -Path $data -Force | Out-Null
if (-not (Test-Path -LiteralPath $instance)) {
    & (Join-Path $repo 'scripts/verification/PrepareVerificationDb.ps1') -Development -InstanceDirectory $instance -Offline:$Offline
}
if (-not (Test-Path -LiteralPath (Join-Path $instance 'preparation.json'))) {
    throw 'Development DB preparation incomplete. Inspect local logs; existing data is never reinitialized.'
}
$config = Join-Path $data 'application.local.properties'
if (-not (Test-Path -LiteralPath $config)) {
    $jwtSecret = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(48))
    $contents = @"
# Generated local-only settings. Do not commit or copy into production.
com.mypetlog.front.url=http://localhost:5173
com.mypetlog.jwt.secret=$jwtSecret
com.mypetlog.payment.toss.secret-key=local-disabled
spring.security.oauth2.client.registration.google.client-id=local-disabled
spring.security.oauth2.client.registration.google.client-secret=local-disabled
spring.security.oauth2.client.registration.google.redirect-uri=http://localhost:8081/login/oauth2/code/google
spring.security.oauth2.client.registration.kakao.client-id=local-disabled
spring.security.oauth2.client.registration.kakao.redirect-uri=http://localhost:8081/login/oauth2/code/kakao
"@
    [IO.File]::WriteAllText($config, $contents, [Text.UTF8Encoding]::new($false))
    $identity = [Security.Principal.WindowsIdentity]::GetCurrent().Name
    & icacls.exe $config /inheritance:r /grant:r "${identity}:F" 'SYSTEM:F' *> $null
    if ($LASTEXITCODE -ne 0) { throw 'Unable to restrict local configuration access.' }
}
$credentials=Get-Content (Join-Path $instance 'credentials.local.json') -Raw | ConvertFrom-Json
$settings=[ordered]@{
    'spring.datasource.url'='jdbc:mysql://127.0.0.1:13306/mypetlog_integration'
    'spring.datasource.username'='mypetlog_test'
    'spring.datasource.password'=$credentials.app
    'spring.flyway.enabled'='true'
    'spring.flyway.user'='root'
    'spring.flyway.password'=$credentials.root
    'com.mypetlog.storage.driver'='local'
    'com.mypetlog.storage.namespace'='development'
    'com.mypetlog.storage.root'=(Join-Path $data 'storage/uploads').Replace('\','/')
    'com.mypetlog.storage.public-base'='http://localhost:8090/uploads'
}
$contents=[IO.File]::ReadAllText($config)
foreach($entry in $settings.GetEnumerator()) {
    $pattern='(?m)^'+[regex]::Escape($entry.Key)+'=[^\r\n]*'
    $line=$entry.Key+'='+$entry.Value
    if([regex]::IsMatch($contents,$pattern)) {$contents=[regex]::Replace($contents,$pattern,[Text.RegularExpressions.MatchEvaluator]{param($match) $line})}
    else {$contents+="`n"+$line}
}
[IO.File]::WriteAllText($config,$contents,[Text.UTF8Encoding]::new($false))
$workspaceOwner = (Get-Acl -LiteralPath $repo).Owner
& icacls.exe $instance /grant:r "${workspaceOwner}:(OI)(CI)F" *> $null
if ($LASTEXITCODE -ne 0) { throw 'Unable to grant the project owner access to the development DB.' }
& icacls.exe $config /grant:r "${workspaceOwner}:F" *> $null
if ($LASTEXITCODE -ne 0) { throw 'Unable to grant the project owner access to the local configuration.' }
New-Item -ItemType Directory -Path (Join-Path $data 'storage/uploads') -Force | Out-Null
try {
    & (Join-Path $PSScriptRoot 'CopySeedAssets.ps1') -TargetRoot (Join-Path $data 'storage/uploads')
} catch {
    Write-Warning "Seed asset copy skipped: $($_.Exception.Message)"
}
Write-Output 'Persistent development DB and local storage configuration ready. Existing data preserved.'
