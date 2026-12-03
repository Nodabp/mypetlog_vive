#Requires -Version 7.0
param([string]$ReleaseId,[switch]$Previous)
$ErrorActionPreference='Stop'
$repo=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'));$launcher=Join-Path $repo '.tools/local-launcher'
if(@([Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()|Where-Object Port -in @(5173,8081,8082,8090,13306)).Count){throw 'Stop local services before switching runtime.'}
. (Join-Path $PSScriptRoot 'RuntimeManifest.ps1')
$active=Get-Content (Join-Path $launcher 'active.json') -Raw|ConvertFrom-Json
if($Previous){if($ReleaseId){throw 'Choose Previous or ReleaseId.'};$ReleaseId=$active.previousReleaseId}
$runtime=Read-LocalRuntime $launcher $ReleaseId
& (Join-Path $runtime.directory 'support/Manager.ps1') -ProjectRoot $repo -RuntimeDirectory $runtime.directory -VerifyOnly
$state=Get-Content (Join-Path $launcher 'state.json') -Raw|ConvertFrom-Json
if($state.releaseId -ne $ReleaseId -or -not $state.validated -or $state.phase -ne 'stopped'){throw 'Runtime validation failed. Active runtime unchanged.'}
@{releaseId=$ReleaseId;previousReleaseId=$active.releaseId;activated=[DateTime]::Now.ToString('s')}|ConvertTo-Json|Set-Content (Join-Path $launcher 'active.tmp')
[IO.File]::Move((Join-Path $launcher 'active.tmp'),(Join-Path $launcher 'active.json'),$true)
Write-Output "Runtime selected: $ReleaseId. DB/data was not rolled back."
