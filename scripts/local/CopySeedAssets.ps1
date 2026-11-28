# Copies committed local seed images from scripts/local/seed-assets/<category>/*.jpg
# into <TargetRoot>/seed/<category>/<file>.jpg and generates 300x300 JPG thumbnails
# under <TargetRoot>/seed/<category>/thumbs/<file>.jpg (compatible with toThumbnailUrl()).
# Idempotent: skips files that already exist with matching SHA-256 (and existing thumbnail).
[CmdletBinding()]
param(
    [string]$TargetRoot,
    [string]$SourceRoot,
    [string]$JavaHome
)
$ErrorActionPreference = 'Stop'
$repo = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
if (-not $SourceRoot) { $SourceRoot = Join-Path $PSScriptRoot 'seed-assets' }
if (-not $TargetRoot) { $TargetRoot = Join-Path $repo '.tools/local-data/storage/uploads' }
if (-not (Test-Path -LiteralPath $SourceRoot)) {
    Write-Warning "Seed asset directory not found: $SourceRoot"
    return
}

$javaExe = $null
if ($JavaHome -and (Test-Path -LiteralPath (Join-Path $JavaHome 'bin/java.exe'))) {
    $javaExe = Join-Path $JavaHome 'bin/java.exe'
} elseif (Test-Path -LiteralPath (Join-Path $repo '.tools/toolchain.local.json')) {
    $tools = Get-Content (Join-Path $repo '.tools/toolchain.local.json') -Raw | ConvertFrom-Json
    $candidate = Join-Path $tools.java 'bin/java.exe'
    if (Test-Path -LiteralPath $candidate) { $javaExe = $candidate }
}
if (-not $javaExe) {
    $cmd = Get-Command java.exe -ErrorAction SilentlyContinue
    if ($cmd) { $javaExe = $cmd.Source }
}
if (-not $javaExe) {
    throw 'Java executable not found for seed thumbnail generation.'
}

$thumbHelper = Join-Path $PSScriptRoot 'GenerateSeedThumbs.java'
New-Item -ItemType Directory -Path $TargetRoot -Force | Out-Null

$copied = 0
$skipped = 0
$thumbsGenerated = 0

$categories = Get-ChildItem -LiteralPath $SourceRoot -Directory | Sort-Object Name
foreach ($cat in $categories) {
    $destDir = Join-Path (Join-Path $TargetRoot 'seed') $cat.Name
    $thumbDir = Join-Path $destDir 'thumbs'
    New-Item -ItemType Directory -Path $destDir -Force | Out-Null
    New-Item -ItemType Directory -Path $thumbDir -Force | Out-Null

    $files = Get-ChildItem -LiteralPath $cat.FullName -File | Where-Object { $_.Extension -in @('.jpg', '.jpeg', '.webp', '.png') } | Sort-Object Name
    foreach ($file in $files) {
        $destFile = Join-Path $destDir $file.Name
        $thumbName = [IO.Path]::GetFileNameWithoutExtension($file.Name) + '.jpg'
        $thumbFile = Join-Path $thumbDir $thumbName

        $srcHash = (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash
        $needCopy = $true
        if (Test-Path -LiteralPath $destFile) {
            $dstHash = (Get-FileHash -LiteralPath $destFile -Algorithm SHA256).Hash
            if ($srcHash -eq $dstHash) { $needCopy = $false }
        }

        if ($needCopy) {
            Copy-Item -LiteralPath $file.FullName -Destination $destFile -Force
            $copied++
        } else {
            $skipped++
        }

        if ($needCopy -or -not (Test-Path -LiteralPath $thumbFile)) {
            $prev = $ErrorActionPreference
            $ErrorActionPreference = 'Continue'
            & $javaExe $thumbHelper $destFile $thumbFile 300 300
            $code = $LASTEXITCODE
            $ErrorActionPreference = $prev
            if ($code -ne 0) { throw "Thumbnail generation failed for $($file.Name) (exit $code)" }
            $thumbsGenerated++
        }
    }
}

Write-Output "Seed assets synced to $TargetRoot (copied=$copied, skipped=$skipped, thumbs=$thumbsGenerated)."
