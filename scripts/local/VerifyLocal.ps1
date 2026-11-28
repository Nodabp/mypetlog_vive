#Requires -Version 7.0
[CmdletBinding()]
param([switch]$AfterRestart,[switch]$DeleteAfterCheck)
$ErrorActionPreference = 'Stop'
$repo = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$launcher = Join-Path $repo '.tools/local-launcher'
$api = 'http://localhost:8081'
$resultFile = Join-Path $launcher 'smoke-result.json'
foreach ($url in @('http://localhost:5173/', "$api/v3/api-docs", 'http://localhost:8082/login', 'http://localhost:8090/health')) {
    if ((Invoke-WebRequest $url -NoProxy).StatusCode -ne 200) { throw "Readiness failed: $url" }
}
if ($AfterRestart) {
    $result = Get-Content $resultFile -Raw | ConvertFrom-Json
    $board = Invoke-RestMethod "$api/api/boards/$($result.boardId)" -NoProxy
    if ($board.data.title -ne 'Local storage verification') { throw 'Board did not survive restart.' }
} else {
    $accountFile = Join-Path $launcher 'smoke-account.local.json'
    if (-not (Test-Path $accountFile)) {
        $suffix = [Guid]::NewGuid().ToString('N').Substring(0,12)
        $account = @{ email="local-$suffix@example.invalid"; password=([Guid]::NewGuid().ToString('N')+'!aA1') }
        $signup = @{ email=$account.email; password=$account.password; nickname='Local verification'; receiverName='Local fixture'; receiverPhone='01000000000'; termsAgreements=@(@{termCode='TERMS001';agreed=$true},@{termCode='TERMS002';agreed=$true}) }
        $null = Invoke-RestMethod "$api/api/signup" -Method Post -ContentType 'application/json' -Body ($signup | ConvertTo-Json -Depth 5) -NoProxy
        $account | ConvertTo-Json | Set-Content $accountFile
    } else { $account = Get-Content $accountFile -Raw | ConvertFrom-Json }
    $login = Invoke-RestMethod "$api/api/auth/login" -Method Post -ContentType 'application/json' -Body (@{username=$account.email;password=$account.password;rememberMe=$false}|ConvertTo-Json) -NoProxy
    $token = $login.data.accessToken
    if (-not $token) { throw 'Local login returned no access token.' }
    $headers = @{Authorization="Bearer $token"}
    $board = Invoke-RestMethod "$api/api/boards" -Method Post -Headers $headers -ContentType 'application/json' -Body (@{title='Local storage verification';content='Synthetic local DB and disk verification record.';categoryId=1;petTypesId=1}|ConvertTo-Json) -NoProxy
    $boardId = $board.data.id
    if (-not $boardId) { throw 'Board creation returned no ID.' }
    Add-Type -AssemblyName System.Drawing
    $image = Join-Path $launcher 'smoke.png'
    $bitmap = [Drawing.Bitmap]::new(32,32)
    try { $bitmap.SetPixel(0,0,[Drawing.Color]::Purple); $bitmap.Save($image,[Drawing.Imaging.ImageFormat]::Png) } finally { $bitmap.Dispose() }
    $upload = Invoke-RestMethod "$api/api/files/upload" -Method Post -Headers $headers -Form @{file=(Get-Item $image);targetType='BOARD';targetId=[string]$boardId} -NoProxy
    $result = @{ boardId=$boardId; publicUrl=$upload.data.publicUrl; storagePath=$upload.data.fileName }
    if (-not $result.storagePath -or -not $result.publicUrl.StartsWith('http://localhost:8090/uploads/')) { throw 'Upload did not use local storage.' }
    $result | ConvertTo-Json | Set-Content $resultFile
}
$response = Invoke-WebRequest $result.publicUrl -NoProxy
if ($response.StatusCode -ne 200 -or $response.Headers.'Content-Type' -notlike 'image/png*') { throw 'Uploaded image HTTP retrieval failed.' }
$source = Join-Path $repo ('.tools/local-data/storage/uploads/'+$result.storagePath)
if (-not (Test-Path $source)) { throw 'Local file is absent from persistent storage.' }
$relativeThumbnail = $result.storagePath -replace '/([^/]+)\.[^.]+$', '/thumbs/$1.jpg'
if ((Invoke-WebRequest ('http://localhost:8090/uploads/'+$relativeThumbnail) -NoProxy).StatusCode -ne 200) { throw 'Thumbnail retrieval failed.' }
$mysql = Get-Content (Join-Path $repo '.tools/mysql.local.json') -Raw | ConvertFrom-Json
$query = [Diagnostics.ProcessStartInfo]::new((Join-Path $mysql.bin 'mysql.exe'))
$query.UseShellExecute=$false; $query.CreateNoWindow=$true; $query.RedirectStandardOutput=$true; $query.RedirectStandardError=$true
if ($result.storagePath -notmatch '^[a-z0-9/_\-.]+$') { throw 'Unexpected generated storage path.' }
foreach ($argument in @(("--defaults-file="+(Join-Path $repo '.tools/local-data/mysql/app-client.cnf')),'--batch','--skip-column-names','--database=mypetlog_integration',("--execute=SELECT COUNT(*) FROM file_uploads WHERE storage_path='"+$result.storagePath+"' AND storage_provider='LOCAL:development' AND deleted_at IS NULL"))) { $query.ArgumentList.Add($argument) }
$process=[Diagnostics.Process]::Start($query)
$output=$process.StandardOutput.ReadToEnd(); $errorOutput=$process.StandardError.ReadToEnd(); $process.WaitForExit()
if ($process.ExitCode -ne 0 -or $output.Trim() -ne '1') { throw 'Local DB upload metadata check failed.' }
if($DeleteAfterCheck) {
    $account=Get-Content (Join-Path $launcher 'smoke-account.local.json') -Raw | ConvertFrom-Json
    $login=Invoke-RestMethod "$api/api/auth/login" -Method Post -ContentType 'application/json' -Body (@{username=$account.email;password=$account.password;rememberMe=$false}|ConvertTo-Json) -NoProxy
    $headers=@{Authorization=('Bearer '+$login.data.accessToken)}
    $null=Invoke-RestMethod ("$api/api/files/delete?storagePath="+[Uri]::EscapeDataString($result.storagePath)) -Method Delete -Headers $headers -NoProxy
    if(Test-Path -LiteralPath $source){throw 'Deleted original still exists.'}
    $missing=Invoke-WebRequest $result.publicUrl -NoProxy -SkipHttpErrorCheck
    $thumbMissing=Invoke-WebRequest ('http://localhost:8090/uploads/'+$relativeThumbnail) -NoProxy -SkipHttpErrorCheck
    if($missing.StatusCode -ne 404 -or $thumbMissing.StatusCode -ne 404){throw 'Deleted images are still public.'}
    Write-Output 'PASS: authenticated deletion, original/thumbnail absent, HTTP 404'
}
if ($AfterRestart) { Write-Output 'PASS: frontend/API/admin, board + local original/thumbnail + DB metadata persistence after restart' }
else { Write-Output 'PASS: frontend/API/admin, signup/login/board, local original + thumbnail, HTTP image, DB metadata' }
