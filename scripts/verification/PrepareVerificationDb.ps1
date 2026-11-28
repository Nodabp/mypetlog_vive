#Requires -Version 7.0
[CmdletBinding()]
param([string]$InstanceDirectory, [string]$GradleUserHome, [switch]$Offline, [switch]$Development)
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $false
$repo = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$backend = Join-Path $repo 'mypetlog-main'
if (-not $InstanceDirectory) { $InstanceDirectory = Join-Path $backend 'build/local-mysql84' }
$InstanceDirectory = [IO.Path]::GetFullPath($InstanceDirectory)
$allowed = [IO.Path]::GetFullPath((Join-Path $backend 'build')) + [IO.Path]::DirectorySeparatorChar
$developmentPath = [IO.Path]::GetFullPath((Join-Path $repo '.tools/local-data/mysql'))
$isDevelopment = $Development -and $InstanceDirectory.Equals($developmentPath, [StringComparison]::OrdinalIgnoreCase)
if ((-not $InstanceDirectory.StartsWith($allowed, [StringComparison]::OrdinalIgnoreCase) -and -not $isDevelopment) -or (Test-Path $InstanceDirectory)) {
    throw 'Preparation requires a new build directory (or the explicit -Development .tools/local-data/mysql directory). Existing instances are never overwritten.'
}
if (@([Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners() | Where-Object Port -eq 13306).Count) { throw 'Verification port 13306 is occupied.' }
$tools = Get-Content (Join-Path $repo '.tools/toolchain.local.json') -Raw | ConvertFrom-Json
$mysql = Get-Content (Join-Path $repo '.tools/mysql.local.json') -Raw | ConvertFrom-Json
$manifest = Get-Content (Join-Path $repo 'config/mysql-verification.json') -Raw | ConvertFrom-Json
$version = (& (Join-Path $mysql.bin 'mysqld.exe') --no-defaults --version) -join ''
if ($mysql.version -ne $manifest.version -or $version -notmatch ([regex]::Escape($manifest.version) + '\b')) { throw 'Install the pinned portable MySQL first.' }
New-Item -ItemType Directory -Path $InstanceDirectory | Out-Null
$identity = [Security.Principal.WindowsIdentity]::GetCurrent().Name
& icacls.exe $InstanceDirectory /inheritance:r /grant:r "${identity}:(OI)(CI)F" 'SYSTEM:(OI)(CI)F' *> $null
if ($LASTEXITCODE -ne 0) { throw 'Unable to restrict access to the new credential directory.' }
if ($isDevelopment) {
    # Codex sandbox and the interactive desktop can run under different Windows accounts.
    $workspaceOwner = (Get-Acl -LiteralPath $repo).Owner
    & icacls.exe $InstanceDirectory /grant:r "${workspaceOwner}:(OI)(CI)F" *> $null
    if ($LASTEXITCODE -ne 0) { throw 'Unable to grant the project owner access to the development DB.' }
}
$savedJava = $env:JAVA_HOME; $savedCache = $env:GRADLE_USER_HOME; $savedSchema = $env:MYPETLOG_SCHEMA_OUTPUT
$process = $null
$cleanupFailed = $false
function Write-Utf8([string]$Name, [string]$Content) { [IO.File]::WriteAllText((Join-Path $InstanceDirectory $Name), $Content, [Text.UTF8Encoding]::new($false)) }
function New-Password { return [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(24)) }
try {
    $env:JAVA_HOME = $tools.java
    $env:GRADLE_USER_HOME = if ($GradleUserHome) { [IO.Path]::GetFullPath($GradleUserHome) } else { Join-Path $backend '.gradle-user-home' }
    $migrationFiles = Get-ChildItem (Join-Path $backend 'mypetlog-common-entity/src/main/resources/db/migration') -Filter 'V*.sql' | Sort-Object Name
    if (-not $migrationFiles) { throw 'No Flyway migrations found in common-entity.' }
    $migrationHash = (($migrationFiles | ForEach-Object { (Get-FileHash $_.FullName -Algorithm SHA256).Hash }) -join '') | ForEach-Object { [BitConverter]::ToString([Security.Cryptography.SHA256]::HashData([Text.Encoding]::UTF8.GetBytes($_))).Replace('-','') }
    $credential = @{root=(New-Password); app=(New-Password); control=(New-Password)}
    Write-Utf8 'credentials.local.json' ($credential | ConvertTo-Json)
    foreach ($account in @(@('app','mypetlog_test'),@('control','mypetlog_control'),@('root','root'))) {
        $file = if ($account[0] -eq 'root') { 'admin-client.cnf' } else { $account[0] + '-client.cnf' }
        Write-Utf8 $file "[client]`nhost=127.0.0.1`nport=13306`nprotocol=TCP`nuser=$($account[1])`npassword=$($credential[$account[0]])`ndefault-character-set=utf8mb4`n"
    }
    $base = (Split-Path $mysql.bin -Parent).Replace('\','/')
    $instance = $InstanceDirectory.Replace('\','/')
    Write-Utf8 'my.ini' "[mysqld]`nbasedir=$base`ndatadir=$instance/data`nport=13306`nbind-address=127.0.0.1`nmysqlx=OFF`nskip-log-bin`nlog-error=$instance/mysql.err.log`npid-file=$instance/mysql.pid`ncharacter-set-server=utf8mb4`ncollation-server=utf8mb4_0900_ai_ci`n"
    & (Join-Path $mysql.bin 'mysqld.exe') "--defaults-file=$InstanceDirectory/my.ini" --initialize-insecure *> (Join-Path $InstanceDirectory 'initialize.log')
    if ($LASTEXITCODE -ne 0) { throw 'MySQL initialization failed; inspect ignored instance logs.' }
    $sql = "ALTER USER 'root'@'localhost' IDENTIFIED BY '$($credential.root)';`nCREATE DATABASE mypetlog_integration CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;`nCREATE USER 'mypetlog_test'@'127.0.0.1' IDENTIFIED BY '$($credential.app)';`nGRANT SELECT,INSERT,UPDATE,DELETE ON mypetlog_integration.* TO 'mypetlog_test'@'127.0.0.1';`nCREATE USER 'mypetlog_control'@'127.0.0.1' IDENTIFIED BY '$($credential.control)';`nGRANT SHUTDOWN ON *.* TO 'mypetlog_control'@'127.0.0.1';`nUSE mypetlog_integration;`n"
    Write-Utf8 'bootstrap.sql' $sql
    $process = Start-Process (Join-Path $mysql.bin 'mysqld.exe') -ArgumentList "--defaults-file=`"$InstanceDirectory/my.ini`" --init-file=`"$InstanceDirectory/bootstrap.sql`"" -WindowStyle Hidden -PassThru
    $ready = $false
    for ($i=0; $i -lt 60; $i++) {
        if ($process.HasExited) { throw 'New MySQL instance exited during preparation.' }
        $null = & (Join-Path $mysql.bin 'mysql.exe') "--defaults-file=$InstanceDirectory/app-client.cnf" --batch --skip-column-names --database=mypetlog_integration --execute='SELECT 1' 2>$null
        if ($LASTEXITCODE -eq 0) { $ready=$true; break }
        Start-Sleep -Seconds 1
    }
    if (-not $ready) { throw 'New MySQL readiness timed out.' }
    # The schema comes from the versioned Flyway migrations (common-entity db/migration), applied with the
    # disposable instance's root account. Credentials travel by environment variable only; apps then run with validate.
    $env:MYPETLOG_MIGRATE_URL = 'jdbc:mysql://127.0.0.1:13306/mypetlog_integration'
    $env:MYPETLOG_MIGRATE_USER = 'root'
    $env:MYPETLOG_MIGRATE_PASSWORD = $credential.root
    $arguments = @('--no-daemon','-I',(Join-Path $PSScriptRoot 'schema.init.gradle'),':mypetlog-api:migrateVerificationSchema')
    if ($Offline) { $arguments += '--offline' }
    Push-Location $backend
    try { & ./gradlew.bat @arguments *> (Join-Path $InstanceDirectory 'schema-migration.log'); $code=$LASTEXITCODE } finally { Pop-Location }
    if ($code -ne 0) { throw 'Flyway schema migration failed; inspect the ignored log.' }
    $result = & (Join-Path $mysql.bin 'mysql.exe') "--defaults-file=$InstanceDirectory/app-client.cnf" --batch --skip-column-names --database=mypetlog_integration --execute='SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE()' 2>$null
    if ($LASTEXITCODE -ne 0 -or [int]$result -le 0) { throw 'Migrated schema is empty or unreachable.' }
    @{version=$mysql.version; port=13306; database='mypetlog_integration'; schemaSha256=$migrationHash; tables=[int]$result; status='prepared'} | ConvertTo-Json | Set-Content (Join-Path $InstanceDirectory 'preparation.json')
    Write-Output "Fresh MySQL $($mysql.version) verification schema prepared ($result tables)."
} finally {
    if ($null -ne $process -and -not $process.HasExited) {
        & (Join-Path $mysql.bin 'mysqladmin.exe') "--defaults-file=$InstanceDirectory/control-client.cnf" shutdown *> (Join-Path $InstanceDirectory 'shutdown.log')
        if ($LASTEXITCODE -ne 0 -or -not $process.WaitForExit(30000)) {
            $cleanupFailed=$true
            if (-not $process.HasExited) { $process.Kill(); $process.WaitForExit() }
        }
    }
    $bootstrap = Join-Path $InstanceDirectory 'bootstrap.sql'
    if (Test-Path $bootstrap) { Remove-Item -LiteralPath $bootstrap }
    $env:JAVA_HOME=$savedJava; $env:GRADLE_USER_HOME=$savedCache; $env:MYPETLOG_SCHEMA_OUTPUT=$savedSchema
    $env:MYPETLOG_MIGRATE_URL=$null; $env:MYPETLOG_MIGRATE_USER=$null; $env:MYPETLOG_MIGRATE_PASSWORD=$null
    if ($cleanupFailed) { throw 'Preparation shutdown failed; only the new process was terminated. Inspect the instance before reusing it.' }
}
