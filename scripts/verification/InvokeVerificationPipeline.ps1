#Requires -Version 7.0
[CmdletBinding()]
param([string]$GradleUserHome)
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $false
$repo = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$stamp = [DateTime]::UtcNow.ToString('yyyyMMdd-HHmmss-fff')
$run = Join-Path $repo "mypetlog-main/build/verification/pipelines/$stamp"
$instance = Join-Path $repo "mypetlog-main/build/pipeline-mysql84/$stamp"
New-Item -ItemType Directory -Path $run -Force | Out-Null
$summary = [ordered]@{status='running'; stages=@(); instance=$instance}
$savedPath = $env:PATH
try {
    & (Join-Path $PSScriptRoot 'InstallToolchain.ps1')
    $tools = Get-Content (Join-Path $repo '.tools/toolchain.local.json') -Raw | ConvertFrom-Json
    $env:PATH = $tools.node + [IO.Path]::PathSeparator + $savedPath
    $summary.stages += 'portable-toolchain'
    Push-Location (Join-Path $repo 'mypetlog_customer-main')
    try { & (Join-Path $tools.node 'npm.cmd') ci --ignore-scripts *> (Join-Path $run 'npm-ci.log'); $code=$LASTEXITCODE } finally { Pop-Location }
    if ($code -ne 0) { throw 'Pinned frontend installation failed; inspect the pipeline log.' }
    $summary.stages += 'npm-ci'
    & (Join-Path $PSScriptRoot 'InstallMySql.ps1')
    $summary.stages += 'portable-mysql'
    & (Join-Path $PSScriptRoot 'PrepareVerificationDb.ps1') -InstanceDirectory $instance -GradleUserHome $GradleUserHome
    $summary.stages += 'fresh-db-schema'
    & (Join-Path $PSScriptRoot 'InvokeVerification.ps1') -Mode All -InstanceDirectory $instance -GradleUserHome $GradleUserHome
    $summary.stages += 'all-verification'
    & (Join-Path $PSScriptRoot 'VerifyDbRestore.ps1') -InstanceDirectory $instance
    $summary.stages += 'backup-restore'
    $summary.status='passed'
} catch { $summary.status='failed'; $summary.error=$_.Exception.Message; throw }
finally {
    $env:PATH=$savedPath
    $summary | ConvertTo-Json -Depth 4 | Set-Content (Join-Path $run 'summary.json')
    Write-Output "Pipeline results: $run"
}
