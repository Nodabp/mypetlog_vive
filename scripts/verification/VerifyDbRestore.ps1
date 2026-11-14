#Requires -Version 7.0
[CmdletBinding()]
param([string]$InstanceDirectory)
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $false
$repo = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
if (-not $InstanceDirectory) { $InstanceDirectory = Join-Path $repo 'mypetlog-main/build/local-mysql84' }
$InstanceDirectory = (Resolve-Path -LiteralPath $InstanceDirectory).Path
$allowed = [IO.Path]::GetFullPath((Join-Path $repo 'mypetlog-main/build')) + [IO.Path]::DirectorySeparatorChar
if (-not $InstanceDirectory.StartsWith($allowed, [StringComparison]::OrdinalIgnoreCase)) { throw 'Only a prepared disposable instance inside the project build directory is supported.' }
$preparation = Get-Content (Join-Path $InstanceDirectory 'preparation.json') -Raw | ConvertFrom-Json
$mysql = Get-Content (Join-Path $repo '.tools/mysql.local.json') -Raw | ConvertFrom-Json
$manifest = Get-Content (Join-Path $repo 'config/mysql-verification.json') -Raw | ConvertFrom-Json
if ($preparation.status -ne 'prepared' -or $preparation.version -ne $manifest.version -or $mysql.version -ne $manifest.version) { throw 'Prepare the pinned MySQL verification instance first.' }
$ini = Get-Content (Join-Path $InstanceDirectory 'my.ini') -Raw
function Ini([string]$Key) {
    $entries=[regex]::Matches($ini,'(?m)^'+[regex]::Escape($Key)+'\s*=\s*([^\r\n]+)\s*$')
    if($entries.Count -ne 1){throw "Invalid instance setting: $Key"}
    return $entries[0].Groups[1].Value.Trim()
}
if ((Ini 'port') -ne '13306' -or (Ini 'bind-address') -ne '127.0.0.1' -or
    [IO.Path]::GetFullPath((Ini 'datadir')) -ne [IO.Path]::GetFullPath((Join-Path $InstanceDirectory 'data')) -or
    [IO.Path]::GetFullPath((Ini 'basedir')) -ne [IO.Path]::GetFullPath((Split-Path $mysql.bin -Parent)) -or
    $ini -match '(?mi)^\s*(!include|init-file|initialize|skip-grant-tables)') { throw 'Unexpected disposable instance configuration.' }
if (@([Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners() | Where-Object Port -eq 13306).Count) { throw 'Verification port is occupied; existing processes are not reused.' }
foreach($client in @('admin-client.cnf','control-client.cnf')) {
    $content=Get-Content (Join-Path $InstanceDirectory $client) -Raw
    foreach($pair in @(@('host','127.0.0.1'),@('port','13306'),@('protocol','TCP'))) {
        $values=[regex]::Matches($content,'(?m)^'+$pair[0]+'\s*=\s*([^\r\n]+)\s*$')
        if($values.Count -ne 1 -or $values[0].Groups[1].Value.Trim() -ne $pair[1]){throw 'Client file must target the dedicated loopback instance.'}
    }
}
$run = Join-Path $InstanceDirectory ('restore-runs/' + [DateTime]::UtcNow.ToString('yyyyMMdd-HHmmss-fff'))
New-Item -ItemType Directory -Path $run -Force | Out-Null
$summary = [ordered]@{status='running'; mysql=$mysql.version; source='mypetlog_integration'; emptySelectRetries=0}
$process = $null
function Query([string]$Sql, [string]$Database='mypetlog_integration') {
    # Only fixed read-only SELECT statements may be retried; DDL/DML run once.
    $attempts=if($Sql.TrimStart().StartsWith('SELECT ',[StringComparison]::OrdinalIgnoreCase)){3}else{1}
    for($attempt=1;$attempt -le $attempts;$attempt++){
        $queryStart=[Diagnostics.ProcessStartInfo]::new((Join-Path $mysql.bin 'mysql.exe'))
        foreach($argument in @("--defaults-file=$InstanceDirectory/admin-client.cnf",'--batch','--raw','--skip-column-names',"--database=$Database","--execute=$Sql")){$queryStart.ArgumentList.Add($argument)}
        $queryStart.UseShellExecute=$false; $queryStart.CreateNoWindow=$true
        $queryStart.RedirectStandardOutput=$true; $queryStart.RedirectStandardError=$true
        $queryStart.StandardOutputEncoding=[Text.UTF8Encoding]::new($false)
        $query=[Diagnostics.Process]::Start($queryStart)
        try {
            $queryOutput=$query.StandardOutput.ReadToEndAsync(); $queryError=$query.StandardError.ReadToEndAsync()
            if(-not $query.WaitForExit(30000)){
                $query.Kill(); $query.WaitForExit()
                throw 'Disposable database query timed out.'
            }
            $output=$queryOutput.GetAwaiter().GetResult().TrimEnd([char[]]"`r`n")
            [IO.File]::WriteAllText((Join-Path $run 'client.err.log'),$queryError.GetAwaiter().GetResult())
            if($query.ExitCode -ne 0){throw 'Disposable database query failed; inspect the ignored client log.'}
            if($output.Length -gt 0){return $output -split '\r?\n'}
            if($attempts -eq 1){return}
            if($attempt -eq $attempts){throw 'Disposable SELECT returned no output after three attempts.'}
            $summary.emptySelectRetries++
            Add-Content -LiteralPath (Join-Path $run 'empty-select-retries.log') -Value "Empty SELECT output with exit 0; retry $attempt of $attempts."
        } finally { $query.Dispose() }
    }
}
try {
    $process=Start-Process (Join-Path $mysql.bin 'mysqld.exe') -ArgumentList "--defaults-file=`"$InstanceDirectory/my.ini`"" -WindowStyle Hidden -PassThru
    $ready=$false
    for($i=0;$i -lt 60;$i++){
        if($process.HasExited){throw 'Disposable MySQL exited before readiness.'}
        $version=& (Join-Path $mysql.bin 'mysql.exe') "--defaults-file=$InstanceDirectory/admin-client.cnf" --batch --skip-column-names --execute='SELECT @@version,@@port' 2>$null
        if($LASTEXITCODE -eq 0 -and ($version -join '') -eq "$($mysql.version)`t13306"){$ready=$true;break}
        Start-Sleep -Seconds 1
    }
    if(-not $ready){throw 'Disposable DB readiness timed out.'}
    $suffix=[Guid]::NewGuid().ToString('N').Substring(0,12)
    $probe='verification_restore_'+$suffix
    $target='mypetlog_restore_'+$suffix
    $summary.target=$target
    Query "CREATE TABLE $probe (id BIGINT PRIMARY KEY, content VARCHAR(200), amount DECIMAL(19,4), moment DATETIME(6), optional_value VARCHAR(20), bytes VARBINARY(8)) CHARACTER SET utf8mb4; INSERT INTO $probe VALUES (1,CONVERT(0xED959CEAB88020F09F90BE USING utf8mb4),123456789012345.6789,'2026-10-27 12:34:56.123456',NULL,0x0001FF),(2,'synthetic backup fixture',-0.0001,'2026-01-01 00:00:00.000001','',0x10);" | Out-Null
    $dump=Join-Path $run 'verification.sql'
    & (Join-Path $mysql.bin 'mysqldump.exe') "--defaults-file=$InstanceDirectory/admin-client.cnf" --single-transaction --routines --triggers --events --hex-blob --set-gtid-purged=OFF --no-tablespaces --skip-dump-date "--result-file=$dump" mypetlog_integration 2>(Join-Path $run 'dump.err.log')
    if($LASTEXITCODE -ne 0){throw 'Logical backup failed.'}
    Query "CREATE DATABASE $target CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci" | Out-Null
    $start=[Diagnostics.ProcessStartInfo]::new((Join-Path $mysql.bin 'mysql.exe'))
    foreach($argument in @("--defaults-file=$InstanceDirectory/admin-client.cnf",'--binary-mode',"--database=$target")){$start.ArgumentList.Add($argument)}
    $start.UseShellExecute=$false; $start.CreateNoWindow=$true
    $start.RedirectStandardInput=$true; $start.RedirectStandardOutput=$true; $start.RedirectStandardError=$true
    $start.StandardInputEncoding=[Text.UTF8Encoding]::new($false)
    $restore=[Diagnostics.Process]::Start($start)
    $stdout=$restore.StandardOutput.ReadToEndAsync();$stderr=$restore.StandardError.ReadToEndAsync()
    $restore.StandardInput.Write([IO.File]::ReadAllText($dump));$restore.StandardInput.Close();$restore.WaitForExit()
    [IO.File]::WriteAllText((Join-Path $run 'restore.err.log'),$stderr.GetAwaiter().GetResult())
    $null=$stdout.GetAwaiter().GetResult()
    if($restore.ExitCode -ne 0){throw 'Restore into the new schema failed.'}
    $tables=@(Query "SELECT table_name FROM information_schema.tables WHERE table_schema=DATABASE() AND table_type='BASE TABLE' ORDER BY table_name")
    $restored=@(Query "SELECT table_name FROM information_schema.tables WHERE table_schema=DATABASE() AND table_type='BASE TABLE' ORDER BY table_name" $target)
    if(($tables -join '|') -ne ($restored -join '|')){throw 'Restored table names differ.'}
    $structure="SELECT table_name,column_name,ordinal_position,column_type,is_nullable,COALESCE(column_default,'<NULL>'),extra,COALESCE(collation_name,'') FROM information_schema.columns WHERE table_schema=DATABASE() ORDER BY table_name,ordinal_position; SELECT table_name,index_name,seq_in_index,COALESCE(column_name,''),non_unique,COALESCE(sub_part,0) FROM information_schema.statistics WHERE table_schema=DATABASE() ORDER BY table_name,index_name,seq_in_index; SELECT table_name,constraint_name,column_name,COALESCE(referenced_table_name,''),COALESCE(referenced_column_name,'') FROM information_schema.key_column_usage WHERE table_schema=DATABASE() ORDER BY table_name,constraint_name,ordinal_position;"
    if(((Query $structure) -join "`n") -cne ((Query $structure $target) -join "`n")){throw 'Restored columns, indexes or foreign keys differ.'}
    foreach($table in $tables){
        if($table -notmatch '^[a-zA-Z0-9_]+$'){throw 'Unexpected verification table name.'}
        $sourceCount=(Query "SELECT COUNT(*) FROM $table") -join ''
        $restoredCount=(Query "SELECT COUNT(*) FROM $table" $target) -join ''
        if($sourceCount -notmatch '^\d+$' -or $restoredCount -notmatch '^\d+$'){throw "Missing or invalid row count for $table."}
        if($sourceCount -cne $restoredCount){throw "Restored row count differs for $table (source=$sourceCount; restored=$restoredCount)."}
    }
    $fixture="SELECT id,HEX(content),CAST(amount AS CHAR),DATE_FORMAT(moment,'%Y-%m-%d %H:%i:%s.%f'),optional_value IS NULL,HEX(optional_value),HEX(bytes) FROM $probe ORDER BY id"
    if(((Query $fixture) -join "`n") -cne ((Query $fixture $target) -join "`n")){throw 'Restored synthetic values differ.'}
    $summary.tables=$tables.Count;$summary.fixtureRows=2;$summary.structureMatched=$true;$summary.rowCountsMatched=$true
    $summary.unicodeDecimalTimestampNullBinaryMatched=$true
    $summary.dumpSha256=(Get-FileHash $dump -Algorithm SHA256).Hash
    $summary.status='passed'
    Write-Output "Backup/restore PASS: $($tables.Count) table structures and row counts; Unicode, decimal, microsecond timestamp, NULL and binary fixtures."
} catch {$summary.status='failed';$summary.error=$_.Exception.Message;throw}
finally {
    if($null -ne $process -and -not $process.HasExited){
        & (Join-Path $mysql.bin 'mysqladmin.exe') "--defaults-file=$InstanceDirectory/control-client.cnf" shutdown *> (Join-Path $run 'shutdown.log')
        if($LASTEXITCODE -ne 0 -or -not $process.WaitForExit(30000)){
            $summary.status='failed'
            if(-not $process.HasExited){$process.Kill();$process.WaitForExit()}
            Write-Warning 'Shutdown failed; terminated only the new verification process.'
        }
    }
    $summary|ConvertTo-Json|Set-Content (Join-Path $run 'summary.json')
    Write-Output "Restore verification results: $run"
}
if($summary.status -ne 'passed'){throw 'Backup/restore verification did not complete.'}
