#Requires -Version 7.0
$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path (Join-Path $PSScriptRoot '../../..')).Path
$root = Join-Path $repo ('mypetlog-main/build/verification/report-tests/' + [Guid]::NewGuid().ToString('N'))
function New-Case([string]$Name) {
    $directory=Join-Path $root $Name
    New-Item -ItemType Directory -Path (Join-Path $directory 'scripts/verification'),(Join-Path $directory 'config') -Force | Out-Null
    Copy-Item (Join-Path $repo 'scripts/verification/ExportCiReport.ps1') (Join-Path $directory 'scripts/verification')
    foreach($file in @('toolchain.json','mysql-verification.json')) { Copy-Item (Join-Path $repo "config/$file") (Join-Path $directory 'config') }
    return $directory
}
function Export-Case([string]$Directory) {
    & (Join-Path $Directory 'scripts/verification/ExportCiReport.ps1') | Out-Null
    return Get-Content (Join-Path $Directory 'mypetlog-main/build/ci-report/summary.json') -Raw | ConvertFrom-Json
}
$missing=New-Case 'missing'
$result=Export-Case $missing
if($result.pipeline -ne 'missing' -or $result.verification -ne 'missing' -or $result.frontendStagePassed -or $result.jarSmokePassed){throw 'Missing evidence must not pass.'}
Write-Output 'CI report: missing evidence PASS'

$failed=New-Case 'failed'
$pipeline=Join-Path $failed 'mypetlog-main/build/verification/pipelines/20261027-120000-000'
$verification=Join-Path $failed 'mypetlog-main/build/verification/runs/20261027-120001-000'
New-Item -ItemType Directory -Path $pipeline,(Join-Path $verification 'core-junit') -Force | Out-Null
'{"status":"failed","error":"SECRET_CANARY_DO_NOT_EXPORT","instance":"C:/private/credentials"}' | Set-Content (Join-Path $pipeline 'summary.json')
'{"status":"failed","stages":[],"error":"SECRET_CANARY_DO_NOT_EXPORT"}' | Set-Content (Join-Path $verification 'summary.json')
'<testsuite tests="2" failures="1" errors="0" skipped="0"><system-out>SECRET_CANARY_DO_NOT_EXPORT</system-out></testsuite>' | Set-Content (Join-Path $verification 'core-junit/TEST-case.xml')
$result=Export-Case $failed
if($result.pipeline -ne 'failed' -or $result.backendJUnit.tests -ne 2 -or $result.backendJUnit.failures -ne 1){throw 'Failure evidence was not retained.'}
foreach($file in Get-ChildItem (Join-Path $failed 'mypetlog-main/build/ci-report') -File){
    if((Get-Content $file.FullName -Raw) -match 'SECRET_CANARY|private/credentials|system-out'){throw 'Private diagnostic text escaped the allowlist.'}
}
Write-Output 'CI report: failed counts retained, private text excluded PASS'

$stale=New-Case 'stale'
$pipeline=Join-Path $stale 'mypetlog-main/build/verification/pipelines/20261027-120000-000'
$verification=Join-Path $stale 'mypetlog-main/build/verification/runs/20261027-110000-000'
New-Item -ItemType Directory -Path $pipeline,$verification -Force | Out-Null
'{"status":"failed"}' | Set-Content (Join-Path $pipeline 'summary.json')
'{"status":"passed","stages":["frontend-tests","jar-smoke"]}' | Set-Content (Join-Path $verification 'summary.json')
$result=Export-Case $stale
if($result.verification -ne 'missing' -or $result.frontendStagePassed -or $result.jarSmokePassed){throw 'A previous successful run was reused.'}
Write-Output 'CI report: stale success rejected PASS'
