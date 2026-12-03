#Requires -Version 7.0
[CmdletBinding()]
param()
$ErrorActionPreference = 'Stop'
$repo = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$launcher = Join-Path $repo '.tools/local-launcher'
New-Item -ItemType Directory -Path $launcher -Force | Out-Null
if (Get-Process MyPetLogLauncher -ErrorAction SilentlyContinue) { throw 'Close the launcher before rebuilding it.' }
$privateShell=Join-Path $launcher 'runtime/powershell'
if(-not(Test-Path (Join-Path $privateShell 'pwsh.exe'))){
    $source=Split-Path (Get-Process -Id $PID).Path -Parent
    New-Item -ItemType Directory -Path $privateShell -Force|Out-Null
    Copy-Item -Path (Join-Path $source '*') -Destination $privateShell -Recurse
}
Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'Bootstrap.ps1') -Destination (Join-Path $launcher 'Start.ps1') -Force
$compiler = Join-Path $env:WINDIR 'Microsoft.NET/Framework64/v4.0.30319/csc.exe'
$exe = Join-Path $launcher 'MyPetLogLauncher.exe'
& $compiler /nologo /target:winexe "/out:$exe" /reference:System.Windows.Forms.dll /reference:System.Drawing.dll /reference:System.Web.Extensions.dll (Join-Path $PSScriptRoot 'Launcher.cs')
if ($LASTEXITCODE -ne 0) { throw 'Launcher compilation failed.' }
@{ powershell7 = (Get-Process -Id $PID).Path } | ConvertTo-Json | Set-Content (Join-Path $launcher 'runtime.json')
Write-Output 'Launcher rebuilt. Existing desktop shortcut remains valid.'
