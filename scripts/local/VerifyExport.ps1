#Requires -Version 7.0
[CmdletBinding()]
param([string]$SnapshotDirectory)
$ErrorActionPreference='Stop'
$repo=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$data=Join-Path $repo '.tools/local-data'
$instance=Join-Path $data 'mysql'
$backupRoot=[IO.Path]::GetFullPath((Join-Path $data 'backups'))+[IO.Path]::DirectorySeparatorChar
if (-not $SnapshotDirectory) { $SnapshotDirectory=(Get-ChildItem $backupRoot -Directory | Sort-Object Name -Descending | Select-Object -First 1).FullName }
$snapshot=[IO.Path]::GetFullPath($SnapshotDirectory)
if (-not $snapshot.StartsWith($backupRoot,[StringComparison]::OrdinalIgnoreCase)) { throw 'Only local backup snapshots are supported.' }
$manifest=Get-Content (Join-Path $snapshot 'manifest.json') -Raw | ConvertFrom-Json
if ((Get-FileHash (Join-Path $snapshot 'database.sql') -Algorithm SHA256).Hash -ne $manifest.dumpSha256) { throw 'DB dump hash mismatch.' }
foreach ($file in $manifest.files) {
    $path=[IO.Path]::GetFullPath((Join-Path $snapshot $file.path))
    if (-not $path.StartsWith($snapshot+[IO.Path]::DirectorySeparatorChar,[StringComparison]::OrdinalIgnoreCase) -or (Get-FileHash $path -Algorithm SHA256).Hash -ne $file.sha256) { throw 'Upload snapshot hash mismatch.' }
}
if (@([Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners() | Where-Object Port -in @(13306,2121,8090,8081,8082)).Count) { throw 'Stop local servers before restore verification.' }
$mysql=Get-Content (Join-Path $repo '.tools/mysql.local.json') -Raw | ConvertFrom-Json
function Query([string]$sql) {
    $info=[Diagnostics.ProcessStartInfo]::new((Join-Path $mysql.bin 'mysql.exe'))
    $info.UseShellExecute=$false; $info.CreateNoWindow=$true; $info.RedirectStandardOutput=$true; $info.RedirectStandardError=$true
    foreach ($argument in @("--defaults-file=$instance/admin-client.cnf",'--batch','--skip-column-names',"--execute=$sql")) { $info.ArgumentList.Add($argument) }
    $process=[Diagnostics.Process]::Start($info)
    $output=$process.StandardOutput.ReadToEnd();$errorOutput=$process.StandardError.ReadToEnd();$process.WaitForExit()
    if ($process.ExitCode -ne 0) { throw 'Local restore SQL failed.' }
    return $output.Trim()
}
$database=$null
$target='local_restore_'+[DateTime]::Now.ToString('yyyyMMddHHmmssfff')
try {
    $database=Start-Process (Join-Path $mysql.bin 'mysqld.exe') -ArgumentList ('"--defaults-file='+$instance+'/my.ini"') -WindowStyle Hidden -PassThru
    $ready=$false
    for ($attempt=0;$attempt -lt 40;$attempt++) {
        if ($database.HasExited) { throw 'Development DB exited.' }
        & (Join-Path $mysql.bin 'mysqladmin.exe') "--defaults-file=$instance/control-client.cnf" ping --silent *> $null
        if ($LASTEXITCODE -eq 0) { $ready=$true;break }; Start-Sleep -Seconds 1
    }
    if (-not $ready) { throw 'Restore DB startup timeout.' }
    $null=Query "CREATE DATABASE $target CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci"
    $restore=Start-Process (Join-Path $mysql.bin 'mysql.exe') -ArgumentList ('"--defaults-file='+$instance+'/admin-client.cnf" --database='+$target) -RedirectStandardInput (Join-Path $snapshot 'database.sql') -RedirectStandardOutput (Join-Path $snapshot 'restore.out.log') -RedirectStandardError (Join-Path $snapshot 'restore.err.log') -WindowStyle Hidden -PassThru
    $restore.WaitForExit(); if ($restore.ExitCode -ne 0) { throw 'Snapshot restore failed; see ignored restore log.' }
    $tables=(Query "SELECT table_name FROM information_schema.tables WHERE table_schema='mypetlog_integration' AND table_type='BASE TABLE' ORDER BY table_name") -split '\r?\n'
    $targetCount=Query "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='$target' AND table_type='BASE TABLE'"
    if ([int]$targetCount -ne $tables.Count) { throw 'Restored table count mismatch.' }
    foreach ($table in $tables) {
        if ($table -notmatch '^[a-z0-9_]+$') { throw 'Unexpected table identifier.' }
        $sourceRows=Query "SELECT COUNT(*) FROM mypetlog_integration.$table"
        $targetRows=Query "SELECT COUNT(*) FROM $target.$table"
        if ($sourceRows -ne $targetRows) { throw "Restored row count mismatch: $table" }
    }
    @{status='passed';restoredSchema=$target;tables=$tables.Count;uploadFiles=@($manifest.files).Count;checks='SQL restore, every table row count, dump and upload SHA256';sameMySqlVersion=$mysql.version} | ConvertTo-Json | Set-Content (Join-Path $snapshot 'restore-verification.json')
    Write-Output "PASS: SQL restored into $target; $($tables.Count) table row counts match; upload hashes match. Source preserved."
} finally {
    if ($database -and -not $database.HasExited) {
        & (Join-Path $mysql.bin 'mysqladmin.exe') "--defaults-file=$instance/control-client.cnf" shutdown *> (Join-Path $snapshot 'restore-shutdown.log')
        if (-not $database.WaitForExit(30000)) { throw 'Restore DB shutdown was not confirmed.' }
    }
}
