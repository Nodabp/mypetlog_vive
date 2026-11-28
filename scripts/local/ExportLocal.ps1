#Requires -Version 7.0
[CmdletBinding()]
param()
$ErrorActionPreference = 'Stop'
$repo = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$data = Join-Path $repo '.tools/local-data'
$instance = Join-Path $data 'mysql'
$stateFile = Join-Path $repo '.tools/local-launcher/state.json'
if (Test-Path $stateFile) {
    $state = Get-Content $stateFile -Raw | ConvertFrom-Json
    if ($state.phase -notin @('stopped','failed')) { throw 'Use launcher 전체 종료 before exporting a consistent DB and file snapshot.' }
}
if (@([Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners() | Where-Object Port -in @(13306,2121,8090,8081,8082)).Count) {
    throw 'Local servers are still running. Existing processes are preserved.'
}
$mysql = Get-Content (Join-Path $repo '.tools/mysql.local.json') -Raw | ConvertFrom-Json
$destination = Join-Path $data ('backups/'+[DateTime]::Now.ToString('yyyyMMdd-HHmmss-fff'))
New-Item -ItemType Directory -Path $destination | Out-Null
$database = $null
try {
    $database = Start-Process (Join-Path $mysql.bin 'mysqld.exe') -ArgumentList ('"--defaults-file='+$instance+'/my.ini"') -WindowStyle Hidden -PassThru
    $ready = $false
    for ($attempt=0; $attempt -lt 40; $attempt++) {
        if ($database.HasExited) { throw 'Development DB exited during export.' }
        & (Join-Path $mysql.bin 'mysqladmin.exe') "--defaults-file=$instance/control-client.cnf" ping --silent *> $null
        if ($LASTEXITCODE -eq 0) { $ready=$true; break }
        Start-Sleep -Seconds 1
    }
    if (-not $ready) { throw 'Development DB startup timeout.' }
    $dumpFile = Join-Path $destination 'database.sql'
    & (Join-Path $mysql.bin 'mysqldump.exe') "--defaults-file=$instance/admin-client.cnf" --single-transaction --no-tablespaces --set-gtid-purged=OFF --routines --events "--result-file=$dumpFile" mypetlog_integration 2> (Join-Path $destination 'dump.err.log')
    if ($LASTEXITCODE -ne 0 -or (Get-Item $dumpFile).Length -eq 0) { throw 'Logical DB export failed. Inspect local export logs.' }
    Copy-Item -LiteralPath (Join-Path $data 'storage/uploads') -Destination (Join-Path $destination 'uploads') -Recurse
    $files = @(Get-ChildItem (Join-Path $destination 'uploads') -File -Recurse | ForEach-Object {
        @{path=[IO.Path]::GetRelativePath($destination,$_.FullName).Replace('\','/');sha256=(Get-FileHash $_.FullName -Algorithm SHA256).Hash}
    })
    @{mysql=$mysql.version;database='mypetlog_integration';sourcePublicBase='http://localhost:8090/uploads';dumpSha256=(Get-FileHash $dumpFile -Algorithm SHA256).Hash;files=$files;status='exported'} | ConvertTo-Json -Depth 5 | Set-Content (Join-Path $destination 'manifest.json')
    Write-Output ('DB and upload snapshot exported: '+$destination)
} finally {
    if ($database -and -not $database.HasExited) {
        & (Join-Path $mysql.bin 'mysqladmin.exe') "--defaults-file=$instance/control-client.cnf" shutdown *> (Join-Path $destination 'shutdown.log')
        if (-not $database.WaitForExit(30000)) { throw 'Export DB shutdown was not confirmed. Inspect the local process before restarting.' }
    }
}
