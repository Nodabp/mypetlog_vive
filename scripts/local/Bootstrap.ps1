# Windows PowerShell 5-compatible entry point: resolve PowerShell again after app updates.
param([switch]$FrontendOnly)
$ErrorActionPreference = 'Stop'
$repo = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$launcher = Join-Path $repo '.tools/local-launcher'
try {
    $candidates = @()
    $command = Get-Command pwsh.exe -ErrorAction SilentlyContinue
    if ($command) { $candidates += $command.Source }
    $candidates += Join-Path $env:ProgramFiles 'PowerShell/7/pwsh.exe'
    $candidates += @(Get-AppxPackage -Name 'OpenAI.CodexPrimaryRuntime*' -ErrorAction SilentlyContinue |
        Sort-Object Version -Descending | ForEach-Object { Join-Path $_.InstallLocation 'dependencies/native/powershell/pwsh.exe' })
    $runtimeFile = Join-Path $launcher 'runtime.json'
    if (Test-Path $runtimeFile) { $candidates += (Get-Content $runtimeFile -Raw | ConvertFrom-Json).powershell7 }
    $pwsh = $candidates | Where-Object { $_ -and (Test-Path -LiteralPath $_) } | Select-Object -First 1
    if (-not $pwsh) { throw 'PowerShell 7 not found. Install PowerShell 7 or run scripts/local/InstallLauncher.ps1 from Codex.' }
    $arguments = @('-NoProfile', '-File', (Join-Path $PSScriptRoot 'Manager.ps1'))
    if ($FrontendOnly) { $arguments += '-FrontendOnly' }
    & $pwsh @arguments
} catch {
    $_ | Out-String | Set-Content (Join-Path $launcher 'bootstrap-error.log')
    Add-Type -AssemblyName System.Windows.Forms
    [System.Windows.Forms.MessageBox]::Show($_.Exception.Message, 'MyPetLog launcher') | Out-Null
    exit 1
}
