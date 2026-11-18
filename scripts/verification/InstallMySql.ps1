#Requires -Version 7.0
[CmdletBinding()]
param()
$ErrorActionPreference = 'Stop'
if (-not $IsWindows -or [Runtime.InteropServices.RuntimeInformation]::OSArchitecture -ne 'X64') { throw 'Windows x64 is required.' }
$repo = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$manifest = Get-Content (Join-Path $repo 'config/mysql-verification.json') -Raw | ConvertFrom-Json
$downloads = Join-Path $repo '.tools/downloads'
New-Item -ItemType Directory -Force -Path $downloads | Out-Null
$archive = Join-Path $downloads $manifest.archive
if (-not (Test-Path $archive)) { Invoke-WebRequest $manifest.url -OutFile $archive -TimeoutSec 300 }
if ((Get-FileHash $archive -Algorithm SHA256).Hash.ToLowerInvariant() -ne $manifest.sha256) { throw 'MySQL archive SHA256 mismatch.' }
$destination = Join-Path $repo ".tools/mysql-$($manifest.version)"
if (-not (Test-Path $destination)) { Expand-Archive $archive -DestinationPath $destination }
$homes = @(Get-ChildItem $destination -Directory | Where-Object { Test-Path (Join-Path $_.FullName 'bin/mysqld.exe') })
if ($homes.Count -ne 1) { throw 'Unexpected MySQL archive layout.' }
$bin = Join-Path $homes[0].FullName 'bin'
$version = (& (Join-Path $bin 'mysqld.exe') --no-defaults --version) -join ''
if ($LASTEXITCODE -ne 0 -or $version -notmatch ([regex]::Escape($manifest.version) + '\b')) { throw 'MySQL executable version mismatch.' }
@{version=$manifest.version; bin=$bin} | ConvertTo-Json | Set-Content (Join-Path $repo '.tools/mysql.local.json')
Write-Output "MySQL $($manifest.version): SHA256 and executable version verified; portable binaries ready."
