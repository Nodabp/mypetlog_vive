# Shared validation for activation and startup. Never execute paths from an unchecked pointer.
function Read-LocalRuntime([string]$Launcher,[string]$ReleaseId) {
    if($ReleaseId -notmatch '^\d{8}-\d{6}-\d{3}$'){throw 'Invalid local runtime release ID.'}
    $directory=Join-Path $Launcher ('releases/'+$ReleaseId)
    $manifest=Get-Content (Join-Path $directory 'manifest.json') -Raw|ConvertFrom-Json
    if($manifest.releaseId -ne $ReleaseId){throw 'Local runtime manifest identity mismatch.'}
    if(-not $manifest.files){throw 'Local runtime manifest has no file checksums.'}
    $prefix=[IO.Path]::GetFullPath($directory)+[IO.Path]::DirectorySeparatorChar
    foreach($entry in $manifest.files){
        $file=[IO.Path]::GetFullPath((Join-Path $directory $entry.path))
        if(-not $file.StartsWith($prefix,[StringComparison]::OrdinalIgnoreCase) -or (Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash -ne $entry.sha256){throw 'Local runtime file is missing or changed. Keep the previous release or prepare an update.'}
    }
    return @{directory=$directory;manifest=$manifest}
}
