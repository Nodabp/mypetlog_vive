#Requires -Version 7.0
$ErrorActionPreference='Stop'
. (Join-Path $PSScriptRoot 'RuntimeManifest.ps1')
$repo=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$testRoot=Join-Path $repo ('.tools/local-launcher/manifest-tests/'+[Guid]::NewGuid().ToString('N'))
$id='20990101-000000-001';$release=Join-Path $testRoot ('releases/'+$id)
New-Item -ItemType Directory -Path $release -Force|Out-Null
$file=Join-Path $release 'app.txt';Set-Content $file 'captured runtime'
$manifest=@{releaseId=$id;files=@(@{path='app.txt';sha256=(Get-FileHash $file -Algorithm SHA256).Hash})}
$manifest|ConvertTo-Json -Depth 4|Set-Content (Join-Path $release 'manifest.json')
$null=Read-LocalRuntime $testRoot $id
Set-Content (Join-Path $testRoot 'working-source.txt') 'a source edit does not affect captured runtime'
$null=Read-LocalRuntime $testRoot $id
Set-Content $file 'tampered';$rejected=$false
try{$null=Read-LocalRuntime $testRoot $id}catch{$rejected=$true}
if(-not $rejected){throw 'Changed release was not rejected.'}
$manifest.files=@(@{path='../outside.txt';sha256='unused'})
$manifest|ConvertTo-Json -Depth 4|Set-Content (Join-Path $release 'manifest.json')
$rejected=$false;try{$null=Read-LocalRuntime $testRoot $id}catch{$rejected=$true}
if(-not $rejected){throw 'Outside release path was not rejected.'}
Write-Output 'PASS: valid manifest, independent source edit, tamper rejection, path boundary (4 checks)'
