#Requires -Version 7.0
# Called by Manager after starting its dedicated DB, before starting either app.
param([string]$ProjectRoot)
$ErrorActionPreference='Stop'
$repo=if($ProjectRoot){[IO.Path]::GetFullPath($ProjectRoot)}else{[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))}
$mysql=Get-Content (Join-Path $repo '.tools/mysql.local.json') -Raw | ConvertFrom-Json
$instance=Join-Path $repo '.tools/local-data/mysql'
$root=[IO.Path]::GetFullPath((Join-Path $repo '.tools/local-data/storage/uploads'))
function Query([string]$sql) {
    $info=[Diagnostics.ProcessStartInfo]::new((Join-Path $mysql.bin 'mysql.exe'))
    $info.UseShellExecute=$false;$info.CreateNoWindow=$true;$info.RedirectStandardOutput=$true;$info.RedirectStandardError=$true
    foreach($argument in @("--defaults-file=$instance/app-client.cnf",'--batch','--raw','--skip-column-names','--database=mypetlog_integration',"--execute=$sql")){$info.ArgumentList.Add($argument)}
    $process=[Diagnostics.Process]::Start($info)
    $output=$process.StandardOutput.ReadToEnd();$errorOutput=$process.StandardError.ReadToEnd();$process.WaitForExit()
    if($process.ExitCode -ne 0){throw 'Local storage migration query failed.'}
    return $output.TrimEnd([char[]]"`r`n")
}
if((Query 'SELECT @@port') -ne '13306'){throw 'Unexpected development DB port.'}
$rows=Query "SELECT id,storage_path,checksum,public_url FROM file_uploads WHERE storage_provider='FTP' AND deleted_at IS NULL ORDER BY id"
if(-not $rows){return}
if((Query 'SELECT COUNT(*) FROM ftp_recovery_tasks') -ne '0'){throw 'Pending recovery tasks must be reconciled before switching storage. Existing tasks preserved.'}
$ids=@()
foreach($row in ($rows -split '\r?\n')) {
    $columns=$row -split "`t"
    if($columns.Count -ne 4 -or $columns[0] -notmatch '^\d+$' -or $columns[1] -notmatch '^[a-z0-9_/-]+\.[a-z0-9]+$' -or $columns[1].Contains('..') -or $columns[2] -notmatch '^[a-fA-F0-9]{64}$' -or $columns[3] -ne ('http://localhost:8090/uploads/'+$columns[1])){throw 'Legacy metadata is not verified local development data. Explicit import required.'}
    $file=[IO.Path]::GetFullPath((Join-Path $root $columns[1]))
    if(-not $file.StartsWith($root+[IO.Path]::DirectorySeparatorChar,[StringComparison]::OrdinalIgnoreCase) -or (Get-FileHash $file -Algorithm SHA256).Hash -ne $columns[2]){throw 'Legacy local file checksum mismatch. No metadata changed.'}
    $thumbnail=$columns[1] -replace '/([^/]+)\.[^.]+$','/thumbs/$1.jpg'
    if(-not(Test-Path -LiteralPath (Join-Path $root $thumbnail))){throw 'Legacy thumbnail missing. No metadata changed.'}
    $ids+=$columns[0]
}
# Every row was checked before any update. Existing bytes, keys and public URLs remain intact.
$null=Query ("START TRANSACTION; UPDATE file_uploads SET storage_provider='LOCAL:development' WHERE storage_provider='FTP' AND id IN ("+($ids -join ',')+"); COMMIT;")
Write-Output "Verified local metadata migrated: $($ids.Count) files."
