#Requires -Version 7.0
[CmdletBinding()]
param(
    [ValidateSet('Core', 'LocalDb', 'All')][string]$Mode = 'Core',
    [string]$JavaHome,
    [string]$NodeHome,
    [string]$BackendDirectory,
    [string]$GradleUserHome,
    [string]$MySqlBin,
    [string]$InstanceDirectory,
    [switch]$Offline
)
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $false
$repo = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$backend = Join-Path $repo 'mypetlog-main'
if ($BackendDirectory) {
    $candidate = (Resolve-Path -LiteralPath $BackendDirectory).Path
    if (-not $candidate.StartsWith($repo + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase) -or
        -not (Test-Path -LiteralPath (Join-Path $candidate 'settings.gradle'))) {
        throw 'BackendDirectory must be a prepared backend project inside this workspace.'
    }
    $backend = $candidate
}
$frontend = Join-Path $repo 'mypetlog_customer-main'
$manifest = Get-Content -Raw -LiteralPath (Join-Path $repo 'config/toolchain.json') | ConvertFrom-Json
$localTools = Join-Path $repo '.tools/toolchain.local.json'
if (Test-Path -LiteralPath $localTools) {
    $homes = Get-Content -Raw -LiteralPath $localTools | ConvertFrom-Json
    if (-not $JavaHome) { $JavaHome = $homes.java }
    if (-not $NodeHome) { $NodeHome = $homes.node }
}
if (-not $JavaHome) { $JavaHome = $env:JAVA_HOME }
if (-not $MySqlBin -and (Test-Path (Join-Path $repo '.tools/mysql.local.json'))) {
    $mysqlTools = Get-Content (Join-Path $repo '.tools/mysql.local.json') -Raw | ConvertFrom-Json
    $MySqlBin = $mysqlTools.bin
    if (-not $InstanceDirectory) { $InstanceDirectory = Join-Path $backend 'build/local-mysql84' }
}
if (-not $InstanceDirectory) { $InstanceDirectory = Join-Path $backend 'build/local-mysql' }
if (-not $JavaHome) { throw 'Pass -JavaHome or set JAVA_HOME to a JDK 25 installation.' }
$java = Join-Path $JavaHome 'bin/java.exe'
if (-not (Test-Path -LiteralPath $java)) { throw 'The specified JDK is unavailable.' }
$npm = if ($NodeHome) { Join-Path $NodeHome 'npm.cmd' } else { (Get-Command npm.cmd -ErrorAction Stop).Source }
$node = if ($NodeHome) { Join-Path $NodeHome 'node.exe' } else { (Get-Command node.exe -ErrorAction Stop).Source }
$nodeVersion = (& $node --version).Trim()
$npmVersion = (& $npm --version).Trim()
$javaVersion = (& $java --version 2>&1) -join "`n"
if ($nodeVersion -ne ('v' + $manifest.node.version) -or $npmVersion -ne $manifest.npm.version -or
    $javaVersion -notmatch ('(?m)^openjdk ' + [regex]::Escape($manifest.java.runtimeVersion) + '(\s|$)')) {
    throw 'Use the pinned portable toolchain: run scripts/verification/InstallToolchain.ps1 or pass matching -NodeHome/-JavaHome.'
}
$run = Join-Path $backend ('build/verification/runs/' + [DateTime]::UtcNow.ToString('yyyyMMdd-HHmmss-fff'))
New-Item -ItemType Directory -Path $run -Force | Out-Null
$gradle = @('--no-daemon', '--rerun-tasks')
if ($Offline) { $gradle += '--offline' }
$savedEnvironment = @{}
$changedNames = @('JAVA_HOME','GRADLE_USER_HOME','PATH','SERVER_ADDRESS','VITE_API_SERVER_HOST','VITE_TOSS_CLIENTKEY','VITE_TOSS_CUSTOMERKEY')
$existing = @(Get-ChildItem Env: | Where-Object {
    $_.Name -match '^(SPRING_|COM_MYPETLOG_|MYPETLOG_|VITE_)' -or
    $_.Name -in @('JAVA_TOOL_OPTIONS','JDK_JAVA_OPTIONS','_JAVA_OPTIONS') + $changedNames
})
foreach ($item in $existing) { $savedEnvironment[$item.Name] = $item.Value; Remove-Item -LiteralPath ('Env:' + $item.Name) }
$dbProcess = $null
$apps = @()
$credential = $null
$summary = [ordered]@{mode=$Mode; status='running'; backend=$backend; node=$manifest.node.version; npm=$npmVersion; java=$manifest.java.runtimeVersion; gradle=$manifest.gradle.version; stages=@(); junitTests=0}

function Invoke-Checked([string]$Name, [string]$Executable, [string[]]$CommandArguments, [string]$WorkingDirectory) {
    $log = Join-Path $run ($Name + '.log')
    Push-Location $WorkingDirectory
    try {
        & $Executable @CommandArguments *> $log
        $code = $LASTEXITCODE
    } finally { Pop-Location }
    if ($null -ne $credential) {
        $content = [IO.File]::ReadAllText($log)
        foreach ($secret in $credential.PSObject.Properties) {
            if (-not [string]::IsNullOrEmpty([string]$secret.Value)) { $content = $content.Replace([string]$secret.Value, '[REDACTED]') }
        }
        [IO.File]::WriteAllText($log, $content)
    }
    if ($code -ne 0) { throw "$Name failed (exit $code). Inspect the ignored log: $log" }
    $summary.stages += $Name
    Write-Output "$Name PASS"
}

function Save-TestReports([string]$Stage, [string[]]$ExpectedSuites) {
    $destination = Join-Path $run $Stage
    New-Item -ItemType Directory -Path $destination | Out-Null
    $found = @{}
    $count = 0
    foreach ($report in Get-ChildItem "$backend/*/build/test-results/test/TEST-*.xml") {
        [xml]$document = Get-Content -Raw -LiteralPath $report.FullName
        $suite = $document.testsuite
        if ($suite.name -notin $ExpectedSuites) { continue }
        if ([int]$suite.tests -le 0 -or [int]$suite.failures -ne 0 -or [int]$suite.errors -ne 0 -or [int]$suite.skipped -ne 0) {
            throw "Unexpected failures, empty suite or skipped tests: $($suite.name)"
        }
        $found[$suite.name] = $true
        $count += [int]$suite.tests
        Copy-Item -LiteralPath $report.FullName -Destination $destination
    }
    foreach ($suite in $ExpectedSuites) { if (-not $found.ContainsKey($suite)) { throw "Missing test suite: $suite" } }
    $summary.junitTests += $count
    Write-Output "$Stage JUnit tests=$count; failures/errors/skipped=0"
}

function Assert-PortsUnused([int[]]$Ports) {
    $listeners = [System.Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()
    if (@($listeners | Where-Object { $_.Port -in $Ports }).Count) { throw 'A verification port is occupied; existing services will not be reused or stopped.' }
}

function Get-IniValue([string]$Content, [string]$Key) {
    $matches = [regex]::Matches($Content, '(?m)^' + [regex]::Escape($Key) + '\s*=\s*([^\r\n]+)\s*$')
    if ($matches.Count -ne 1) { throw "Dedicated instance must specify exactly one $Key setting." }
    return $matches[0].Groups[1].Value.Trim()
}

function Read-SharedLog([string]$Path) {
    $stream = [IO.File]::Open($Path, [IO.FileMode]::Open, [IO.FileAccess]::Read, [IO.FileShare]::ReadWrite)
    $reader = [IO.StreamReader]::new($stream)
    try { return $reader.ReadToEnd() } finally { $reader.Dispose() }
}

try {
    $env:PATH = (Split-Path -Parent $node) + [IO.Path]::PathSeparator + (Join-Path $JavaHome 'bin') + [IO.Path]::PathSeparator + $savedEnvironment['PATH']
    $env:JAVA_HOME = $JavaHome
    $env:GRADLE_USER_HOME = if ($GradleUserHome) { [IO.Path]::GetFullPath($GradleUserHome) } else { Join-Path $repo 'mypetlog-main/.gradle-user-home' }
    $env:MYPETLOG_RUN_EXTERNAL_TESTS = 'false'
    $env:SPRING_PROFILES_ACTIVE = 'test'
    $env:SERVER_ADDRESS = '127.0.0.1'
    $env:VITE_API_SERVER_HOST = 'http://127.0.0.1:8081'
    $env:VITE_TOSS_CLIENTKEY = ''
    $env:VITE_TOSS_CUSTOMERKEY = ''
    if ($Mode -in @('Core', 'All')) {
        Invoke-Checked 'frontend-tests' $npm @('run','test:auth') $frontend
        Invoke-Checked 'frontend-lint' $npm @('run','lint') $frontend
        Invoke-Checked 'frontend-build' $node @((Join-Path $PSScriptRoot 'BuildFrontend.mjs')) $frontend
        $arguments = $gradle + @(':mypetlog-common-core:test','--tests','*SettingsPropertiesTest','--tests','*RuntimeSettingsValidatorTest','--tests','*JsonUtilsContractTest',
            ':mypetlog-api:test','--tests','*ApiSettingsConfigurationTest','--tests','*ProfileIsolationTest',
            '--tests','com.mypetlog.mypetlogapi.file.FtpStorageIntegrationTest','--tests','*ShopProductFileSafetyTest','--tests','*SearchSortPolicyTest','--tests','*SearchSortHttpTest','--tests','*ShopCancellationStateTest','--tests','*ShopPointRefundTest','--tests','*ShopApprovalReplayTest','--tests','*OrderPaymentAmountTest','--tests','*ApprovalAttemptTest','--tests','*PaymentGatewayHttpContractTest','--tests','*RecommendationEngineTest','--tests','*InsuranceRecommendationControllerTest',
            ':mypetlog-admin:test','--tests','*AdminSettingsConfigurationTest','--tests','*AdminProfileIsolationTest','--tests','*AdminTemplateContractTest','--tests','*AdminSecurityContractTest','--tests','*AdminAccountIdentityTest','--tests','*AdminPhotoUploadTest','--tests','*AdminFtpStorageIntegrationTest',
            ':mypetlog-api:bootJar',':mypetlog-admin:bootJar')
        Invoke-Checked 'core-gradle' (Join-Path $backend 'gradlew.bat') $arguments $backend
        Save-TestReports 'core-junit' @('com.mypetlog.common.core.config.SettingsPropertiesTest',
            'com.mypetlog.common.core.config.RuntimeSettingsValidatorTest',
            'com.mypetlog.common.core.util.JsonUtilsContractTest',
            'com.mypetlog.mypetlogapi.config.ApiSettingsConfigurationTest','com.mypetlog.mypetlogapi.config.ProfileIsolationTest',
            'com.mypetlog.mypetlogapi.file.FtpStorageIntegrationTest',
            'com.mypetlog.mypetlogapi.shop.ShopProductFileSafetyTest',
            'com.mypetlog.mypetlogapi.search.SearchSortPolicyTest','com.mypetlog.mypetlogapi.search.SearchSortHttpTest',
            'com.mypetlog.mypetlogapi.shop.ShopCancellationStateTest',
            'com.mypetlog.mypetlogapi.shop.ShopPointRefundTest',
            'com.mypetlog.mypetlogapi.shop.ShopApprovalReplayTest','com.mypetlog.mypetlogapi.shop.OrderPaymentAmountTest',
            'com.mypetlog.mypetlogapi.shop.ApprovalAttemptTest',
            'com.mypetlog.mypetlogapi.shop.service.PaymentGatewayHttpContractTest',
            'com.mypetlog.mypetlogapi.insurance.engine.RecommendationEngineTest','com.mypetlog.mypetlogapi.insurance.InsuranceRecommendationControllerTest',
            'com.mypetlog.mypetlogadmin.global.config.AdminSettingsConfigurationTest','com.mypetlog.mypetlogadmin.global.config.AdminProfileIsolationTest',
            'com.mypetlog.mypetlogadmin.global.config.AdminTemplateContractTest',
            'com.mypetlog.mypetlogadmin.global.config.AdminSecurityContractTest',
            'com.mypetlog.mypetlogadmin.global.security.AdminAccountIdentityTest',
            'com.mypetlog.mypetlogadmin.global.file.AdminPhotoUploadTest',
            'com.mypetlog.mypetlogadmin.global.file.AdminFtpStorageIntegrationTest')
    }
    if ($Mode -in @('LocalDb', 'All')) {
        if (-not $MySqlBin) { throw 'LocalDb requires -MySqlBin pointing to the local MySQL bin directory.' }
        $binaryVersion = (& (Join-Path $MySqlBin 'mysqld.exe') --no-defaults --version) -join ''
        if ($LASTEXITCODE -ne 0 -or $binaryVersion -notmatch 'Ver\s+(\d+\.\d+\.\d+)') { throw 'Unable to verify MySQL binary version.' }
        $selectedMySqlVersion = $Matches[1]
        $InstanceDirectory = (Resolve-Path -LiteralPath $InstanceDirectory).Path
        foreach ($file in @('my.ini','credentials.local.json','app-client.cnf','control-client.cnf')) {
            if (-not (Test-Path -LiteralPath (Join-Path $InstanceDirectory $file))) { throw "Prepared dedicated instance is missing $file. See scripts/verification/README.md." }
        }
        $ini = Get-Content -Raw -LiteralPath (Join-Path $InstanceDirectory 'my.ini')
        if ((Get-IniValue $ini 'port') -ne '13306' -or (Get-IniValue $ini 'bind-address') -ne '127.0.0.1') {
            throw 'Only the dedicated loopback instance on port 13306 is supported.'
        }
        $dataDirectory = [IO.Path]::GetFullPath((Get-IniValue $ini 'datadir'))
        if ($dataDirectory -ne [IO.Path]::GetFullPath((Join-Path $InstanceDirectory 'data')) -or
            $ini -match '(?mi)^\s*(!include|init-file|initialize|skip-grant-tables)') {
            throw 'The runner requires the prepared instance data directory and refuses initialization or include directives.'
        }
        foreach ($entry in @(@('app-client.cnf','mypetlog_test'), @('control-client.cnf','mypetlog_control'))) {
            $client = Get-Content -Raw -LiteralPath (Join-Path $InstanceDirectory $entry[0])
            if ((Get-IniValue $client 'host') -ne '127.0.0.1' -or (Get-IniValue $client 'port') -ne '13306' -or
                (Get-IniValue $client 'user') -ne $entry[1] -or (Get-IniValue $client 'protocol') -ne 'TCP') {
                throw 'Client files must point to the dedicated loopback test instance with the expected accounts.'
            }
        }
        $credential = Get-Content -Raw -LiteralPath (Join-Path $InstanceDirectory 'credentials.local.json') | ConvertFrom-Json
        if ([string]::IsNullOrEmpty($credential.app)) { throw 'Dedicated app credential is missing.' }
        Assert-PortsUnused @(13306,8081,8082)
        $dbProcess = Start-Process -FilePath (Join-Path $MySqlBin 'mysqld.exe') -ArgumentList "--defaults-file=`"$InstanceDirectory/my.ini`"" -WindowStyle Hidden -PassThru
        $ready = $false
        for ($attempt=0; $attempt -lt 30; $attempt++) {
            if ($dbProcess.HasExited) { throw 'Dedicated MySQL exited before readiness.' }
            $result = & (Join-Path $MySqlBin 'mysql.exe') "--defaults-file=$InstanceDirectory/app-client.cnf" --batch --skip-column-names --database=mypetlog_integration --execute='SELECT @@port, DATABASE(), @@version' 2>$null
            if ($LASTEXITCODE -eq 0 -and ($result -join '') -eq "13306`tmypetlog_integration`t$selectedMySqlVersion") { $ready=$true; break }
            Start-Sleep -Seconds 1
        }
        if (-not $ready) { throw 'Dedicated DB readiness check failed.' }
        $summary.mysql = $selectedMySqlVersion
        $env:SPRING_DATASOURCE_URL = 'jdbc:mysql://127.0.0.1:13306/mypetlog_integration'
        $env:SPRING_DATASOURCE_USERNAME = 'mypetlog_test'
        $env:SPRING_DATASOURCE_PASSWORD = $credential.app
        $env:SPRING_JPA_HIBERNATE_DDLAUTO = 'validate'
        $env:MYPETLOG_RUN_AUTH_TESTS = 'true'
        $localSuites = @('com.mypetlog.mypetlogapi.login.LocalAuthenticationIntegrationTest',
            'com.mypetlog.mypetlogapi.file.LocalFtpStorageIntegrationTest',
            'com.mypetlog.mypetlogapi.file.LocalFtpRecoveryIntegrationTest',
            'com.mypetlog.mypetlogapi.login.LocalSecurityBoundaryIntegrationTest',
            'com.mypetlog.mypetlogapi.market.LocalMarketAccessIntegrationTest',
            'com.mypetlog.mypetlogapi.chat.LocalMarketChatIntegrationTest',
            'com.mypetlog.mypetlogapi.chat.LocalMarketChatRealtimeIntegrationTest',
            'com.mypetlog.mypetlogapi.login.LocalSignupIntegrationTest','com.mypetlog.mypetlogapi.login.LocalUserInfoIntegrationTest',
            'com.mypetlog.mypetlogapi.login.LocalPetIntegrationTest','com.mypetlog.mypetlogapi.search.LocalSearchSortIntegrationTest',
            'com.mypetlog.mypetlogapi.shop.LocalShopOwnershipIntegrationTest',
            'com.mypetlog.mypetlogapi.shop.LocalShopCancellationIntegrationTest',
            'com.mypetlog.mypetlogapi.shop.LocalShopCouponIntegrationTest',
            'com.mypetlog.mypetlogapi.shop.LocalShopReviewAccessIntegrationTest',
            'com.mypetlog.mypetlogapi.board.LocalCommunityAccessIntegrationTest',
            'com.mypetlog.mypetlogapi.shop.LocalShopApprovalIntegrationTest',
            'com.mypetlog.mypetlogapi.insurance.LocalInsuranceRecommendationIntegrationTest',
            'com.mypetlog.mypetlogapi.MypetlogApiApplicationTests')
        $arguments = $gradle + @(':mypetlog-api:test')
        foreach ($suite in $localSuites) { $arguments += @('--tests', $suite) }
        $adminSuite = 'com.mypetlog.mypetlogadmin.MypetlogAdminApplicationTests'
        $adminBoardSuite = 'com.mypetlog.mypetlogadmin.board.LocalAdminBoardIntegrationTest'
        $adminFtpSuite = 'com.mypetlog.mypetlogadmin.global.file.LocalAdminFtpStorageIntegrationTest'
        $arguments += @(':mypetlog-admin:test','--tests',$adminSuite,'--tests',$adminBoardSuite,'--tests',$adminFtpSuite,':mypetlog-api:bootJar',':mypetlog-admin:bootJar')
        Invoke-Checked 'local-db-gradle' (Join-Path $backend 'gradlew.bat') $arguments $backend
        Save-TestReports 'local-db-junit' ($localSuites + @($adminSuite, $adminBoardSuite, $adminFtpSuite))
        foreach ($module in @('mypetlog-api','mypetlog-admin')) {
            $fixture = (Join-Path $backend "$module/src/test/resources/application-test.properties").Replace('\','/')
            $env:SPRING_CONFIG_IMPORT = "classpath:mypetlog-defaults.properties,file:$fixture"
            $process = Start-Process -FilePath $java -ArgumentList @('-jar',"$backend/$module/build/libs/$module-0.0.1-SNAPSHOT.jar") -WorkingDirectory $repo -WindowStyle Hidden -PassThru -RedirectStandardOutput "$run/$module.out.log" -RedirectStandardError "$run/$module.err.log"
            $apps += $process
            $started = $false
            for ($attempt=0; $attempt -lt 90; $attempt++) {
                if ($process.HasExited) { throw "$module exited before startup. See ignored run logs." }
                if ((Read-SharedLog "$run/$module.out.log") -match 'Started Mypetlog(Api|Admin)Application') { $started=$true; break }
                Start-Sleep -Seconds 1
            }
            if (-not $started) { throw "$module startup timed out." }
        }
        $admin = Invoke-WebRequest 'http://127.0.0.1:8082/login' -TimeoutSec 10 -SkipHttpErrorCheck
        if ($admin.Content -notmatch 'name="_csrf"') { throw 'Admin login form CSRF token is missing.' }
        $adminUnsafe = Invoke-WebRequest 'http://127.0.0.1:8082/login' -Method Post -TimeoutSec 10 -SkipHttpErrorCheck
        if ($adminUnsafe.StatusCode -ne 403) { throw 'Admin login must reject a POST without a CSRF token.' }
        $api = Invoke-WebRequest 'http://127.0.0.1:8081/api/integration-probe' -Method Post -TimeoutSec 10 -SkipHttpErrorCheck
        if ($admin.StatusCode -ne 200 -or $api.StatusCode -ne 401) { throw 'Unexpected smoke HTTP status.' }
        $openapi = Invoke-WebRequest 'http://127.0.0.1:8081/v3/api-docs' -TimeoutSec 30 -SkipHttpErrorCheck
        if ($openapi.StatusCode -ne 200) { throw 'OpenAPI generation failed.' }
        $definition = $openapi.Content | ConvertFrom-Json -AsHashtable
        if (-not $definition.openapi -or -not $definition.paths.ContainsKey('/api/auth/login')) { throw 'Unexpected OpenAPI definition.' }
        foreach ($response in @($admin, $api)) {
            if (($response.Headers['X-Content-Type-Options'] -join '') -ne 'nosniff') { throw 'Expected security response header is missing.' }
        }
        $summary.openapi = $definition.openapi
        $summary.adminCsrf = $true
        $summary.stages += 'jar-smoke'
        Write-Output 'JAR smoke PASS: admin=200 with CSRF, admin POST without token=403, API unauthenticated=401, OpenAPI=200, nosniff headers present'
    }
    $summary.status = 'passed'
} catch {
    $summary.status = 'failed'
    $summary.error = $_.Exception.Message
    throw
} finally {
    foreach ($process in $apps) {
        if (-not $process.HasExited) { $process.Kill(); $process.WaitForExit(10000) | Out-Null }
    }
    if ($null -ne $dbProcess -and -not $dbProcess.HasExited) {
        & (Join-Path $MySqlBin 'mysqladmin.exe') "--defaults-file=$InstanceDirectory/control-client.cnf" shutdown *> "$run/db-shutdown.log"
        if ($LASTEXITCODE -ne 0 -or -not $dbProcess.WaitForExit(30000)) {
            $summary.status = 'failed'
            $summary.cleanupError = 'Dedicated DB shutdown failed; inspect the instance before continuing.'
            Write-Error $summary.cleanupError -ErrorAction Continue
        }
    }
    $summary | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath (Join-Path $run 'summary.json') -Encoding utf8
    $current = @(Get-ChildItem Env: | Where-Object { $_.Name -match '^(SPRING_|COM_MYPETLOG_|MYPETLOG_|VITE_)' -or $_.Name -in $changedNames })
    foreach ($item in $current) { Remove-Item -LiteralPath ('Env:' + $item.Name) }
    foreach ($name in $savedEnvironment.Keys) { Set-Item -LiteralPath ('Env:' + $name) -Value $savedEnvironment[$name] }
    Write-Output "Verification results: $run"
}
if ($summary.status -ne 'passed') { throw 'Verification did not complete successfully.' }
