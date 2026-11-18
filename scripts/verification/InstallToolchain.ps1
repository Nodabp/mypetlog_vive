#Requires -Version 7.0
[CmdletBinding()]
param()
$ErrorActionPreference = 'Stop'
if (-not $IsWindows -or [Runtime.InteropServices.RuntimeInformation]::OSArchitecture -ne 'X64') {
    throw 'This portable toolchain manifest is for Windows x64.'
}
$repo = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$manifest = Get-Content -Raw -LiteralPath (Join-Path $repo 'config/toolchain.json') | ConvertFrom-Json
$tools = Join-Path $repo '.tools'
$downloads = Join-Path $tools 'downloads'
New-Item -ItemType Directory -Force -Path $downloads | Out-Null
$homes = @{}
foreach ($name in @('node','java')) {
    $entry = $manifest.$name
    $archive = Join-Path $downloads $entry.archive
    if (-not (Test-Path -LiteralPath $archive)) {
        Write-Output "Downloading official $name $($entry.version) archive"
        Invoke-WebRequest -Uri $entry.url -OutFile $archive -TimeoutSec 300
    }
    if ((Get-FileHash -LiteralPath $archive -Algorithm SHA256).Hash.ToLowerInvariant() -ne $entry.sha256) {
        throw "$name archive checksum mismatch. Refusing to extract or execute it: $archive"
    }
    $destination = Join-Path $tools $entry.directory
    if (-not (Test-Path -LiteralPath $destination)) {
        Expand-Archive -LiteralPath $archive -DestinationPath $destination
    }
    $relativeExecutable = if ($name -eq 'node') { 'node.exe' } else { 'bin/java.exe' }
    $candidates = @(Get-ChildItem -LiteralPath $destination -Directory | Where-Object {
        Test-Path -LiteralPath (Join-Path $_.FullName $relativeExecutable)
    })
    if ($candidates.Count -ne 1) { throw "Unexpected $name archive layout or incomplete extraction: $destination" }
    $homes[$name] = $candidates[0].FullName
    $executable = Join-Path $homes[$name] $relativeExecutable
    $version = (& $executable --version 2>&1) -join "`n"
    if ($LASTEXITCODE -ne 0 -or $version -notmatch [regex]::Escape($entry.version)) { throw "Unexpected $name runtime version." }
    Write-Output "$name $($entry.version): SHA256 and executable version verified"
}
$npm = Join-Path $homes.node 'npm.cmd'
$savedPath = $env:PATH
try {
    $env:PATH = $homes.node + ';' + $env:PATH
    $npmVersion = (& $npm --version).Trim()
    if ($LASTEXITCODE -ne 0) { throw 'Unable to read portable npm version.' }
    if ($npmVersion -ne $manifest.npm.version) {
        # The prefix is the verified project-local Node home, never the system installation.
        & $npm install --global --prefix $homes.node --registry https://registry.npmjs.org --ignore-scripts --no-audit --no-fund "npm@$($manifest.npm.version)"
        if ($LASTEXITCODE -ne 0) { throw 'Unable to install pinned portable npm.' }
    }
    $npmVersion = (& $npm --version).Trim()
    if ($LASTEXITCODE -ne 0 -or $npmVersion -ne $manifest.npm.version) { throw 'Unexpected portable npm version.' }
    Write-Output "npm ${npmVersion}: project-local installation verified"
} finally {
    $env:PATH = $savedPath
}
$homes | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $tools 'toolchain.local.json') -Encoding utf8
Write-Output 'Portable toolchain ready in ignored .tools; system installations and PATH were not changed.'
