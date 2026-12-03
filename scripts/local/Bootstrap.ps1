# Windows PowerShell 5-compatible entry point: resolve PowerShell again after app updates.
param([switch]$FrontendOnly)
$ErrorActionPreference = 'Stop'
$repo = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$launcher = Join-Path $repo '.tools/local-launcher'
try {
    $candidates = @()
    $candidates += Join-Path $launcher 'runtime/powershell/pwsh.exe'
    $command = Get-Command pwsh.exe -ErrorAction SilentlyContinue
    if ($command) { $candidates += $command.Source }
    $candidates += Join-Path $env:ProgramFiles 'PowerShell/7/pwsh.exe'
    $candidates += @(Get-AppxPackage -Name 'OpenAI.CodexPrimaryRuntime*' -ErrorAction SilentlyContinue |
        Sort-Object Version -Descending | ForEach-Object { Join-Path $_.InstallLocation 'dependencies/native/powershell/pwsh.exe' })
    $runtimeFile = Join-Path $launcher 'runtime.json'
    if (Test-Path $runtimeFile) { $candidates += (Get-Content $runtimeFile -Raw | ConvertFrom-Json).powershell7 }
    $pwsh = $candidates | Where-Object { $_ -and (Test-Path -LiteralPath $_) } | Select-Object -First 1
    if (-not $pwsh) { throw 'PowerShell 7 not found. Install PowerShell 7 or run scripts/local/InstallLauncher.ps1 from Codex.' }
    $pointer=Join-Path $launcher 'active.json'
    if($FrontendOnly -and (Test-Path (Join-Path $launcher 'frontend-active.json'))){$pointer=Join-Path $launcher 'frontend-active.json'}
    if(-not(Test-Path $pointer)){throw '전체 실행본은 DB 호환성 확인이 필요합니다. 현재는 프론트만 시작을 사용해 주세요.'}
    $active=Get-Content $pointer -Raw | ConvertFrom-Json
    if($active.releaseId -notmatch '^\d{8}-\d{6}-\d{3}$'){throw 'Invalid prepared runtime. Run PrepareRuntime.ps1.'}
    $release=Join-Path $launcher ('releases/'+$active.releaseId)
    $arguments = @('-NoProfile', '-File', (Join-Path $release 'support/Manager.ps1'), '-ProjectRoot', $repo, '-RuntimeDirectory', $release)
    if ($FrontendOnly) { $arguments += '-FrontendOnly' }
    & $pwsh @arguments
} catch {
    $_ | Out-String | Set-Content (Join-Path $launcher 'bootstrap-error.log')
    Add-Type -AssemblyName System.Windows.Forms
    [System.Windows.Forms.MessageBox]::Show($_.Exception.Message, 'MyPetLog launcher') | Out-Null
    exit 1
}
