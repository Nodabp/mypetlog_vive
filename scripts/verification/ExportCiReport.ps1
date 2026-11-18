#Requires -Version 7.0
[CmdletBinding()]
param()
$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$backend = Join-Path $repo 'mypetlog-main'
$destination = Join-Path $backend 'build/ci-report'
New-Item -ItemType Directory -Path $destination -Force | Out-Null
function Latest([string]$Directory, [string]$Minimum='') {
    if (-not (Test-Path $Directory)) { return $null }
    return Get-ChildItem $Directory -Directory | Where-Object { $_.Name -match '^\d{8}-\d{6}-\d{3}$' -and $_.Name -ge $Minimum } | Sort-Object Name | Select-Object -Last 1
}
function Read-Summary($Directory) {
    if ($null -eq $Directory) { return $null }
    $file = Join-Path $Directory.FullName 'summary.json'
    if (Test-Path $file) { return Get-Content $file -Raw | ConvertFrom-Json }
    return $null
}
function Status($Summary) { if ($null -ne $Summary -and $Summary.status -in @('passed','failed','running')) { return $Summary.status }; return 'missing' }
$pipelineDirectory = Latest (Join-Path $backend 'build/verification/pipelines')
$pipeline = Read-Summary $pipelineDirectory
$verificationDirectory = if ($null -ne $pipelineDirectory) { Latest (Join-Path $backend 'build/verification/runs') $pipelineDirectory.Name } else { $null }
$verification = Read-Summary $verificationDirectory
$restore = $null
if ($null -ne $pipelineDirectory) {
    # Derive the private instance path ourselves; never publish or follow a path from a summary.
    $restore = Read-Summary (Latest (Join-Path $backend "build/pipeline-mysql84/$($pipelineDirectory.Name)/restore-runs"))
}
$junit = [ordered]@{tests=0; failures=0; errors=0; skipped=0}
if ($null -ne $verificationDirectory) {
    foreach ($stage in @('core-junit','local-db-junit')) {
        $directory = Join-Path $verificationDirectory.FullName $stage
        if (-not (Test-Path $directory)) { continue }
        foreach ($file in Get-ChildItem $directory -Filter 'TEST-*.xml') {
            [xml]$document = Get-Content $file.FullName -Raw
            foreach ($key in @('tests','failures','errors','skipped')) { $junit[$key] += [int]$document.testsuite.$key }
        }
    }
}
$manifest = Get-Content (Join-Path $repo 'config/toolchain.json') -Raw | ConvertFrom-Json
$mysql = Get-Content (Join-Path $repo 'config/mysql-verification.json') -Raw | ConvertFrom-Json
$report = [ordered]@{
    pipeline=Status $pipeline
    verification=Status $verification
    restore=Status $restore
    node=[string]$manifest.node.version
    java=[string]$manifest.java.runtimeVersion
    gradle=[string]$manifest.gradle.version
    mysql=[string]$mysql.version
    backendJUnit=$junit
    frontendStagePassed=($null -ne $verification -and 'frontend-tests' -in $verification.stages)
    jarSmokePassed=($null -ne $verification -and 'jar-smoke' -in $verification.stages)
    restoredTables=if ($null -ne $restore) { [int]$restore.tables } else { 0 }
    structureMatched=($null -ne $restore -and $restore.structureMatched -eq $true)
    rowCountsMatched=($null -ne $restore -and $restore.rowCountsMatched -eq $true)
    syntheticValuesMatched=($null -ne $restore -and $restore.unicodeDecimalTimestampNullBinaryMatched -eq $true)
}
$report | ConvertTo-Json -Depth 5 | Set-Content (Join-Path $destination 'summary.json')
@(
    '# Application verification', '',
    "Pipeline: $($report.pipeline). Application: $($report.verification). Restore: $($report.restore).", '',
    "Backend JUnit: $($junit.tests) tests, $($junit.failures) failures, $($junit.errors) errors, $($junit.skipped) skipped.",
    "Frontend test stage passed: $($report.frontendStagePassed). JAR smoke passed: $($report.jarSmokePassed).",
    "MySQL $($report.mysql): $($report.restoredTables) tables compared; structure=$($report.structureMatched), row counts=$($report.rowCountsMatched), synthetic values=$($report.syntheticValuesMatched).", '',
    'Only aggregate results are exported. Raw logs, database files, credentials and dumps stay on the runner.'
) | Set-Content (Join-Path $destination 'verification.md')
Write-Output 'CI aggregate report exported (two allowlisted files).'
