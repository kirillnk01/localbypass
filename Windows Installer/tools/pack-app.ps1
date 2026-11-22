param(
    [Parameter(Mandatory = $true)][string]$Source,
    [Parameter(Mandatory = $true)][string]$Destination
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem

$sourcePath = (Resolve-Path -LiteralPath $Source).Path
if (-not (Test-Path -LiteralPath $sourcePath -PathType Container)) {
    throw "Папка приложения не найдена: $sourcePath"
}

$destinationPath = [System.IO.Path]::GetFullPath($Destination)
$destinationDir = [System.IO.Path]::GetDirectoryName($destinationPath)
[System.IO.Directory]::CreateDirectory($destinationDir) | Out-Null

$tempPath = "$destinationPath.tmp"
foreach ($path in @($tempPath, $destinationPath)) {
    if (Test-Path -LiteralPath $path) {
        [System.IO.File]::SetAttributes($path, [System.IO.FileAttributes]::Normal)
        Remove-Item -LiteralPath $path -Force
    }
}

[System.IO.Compression.ZipFile]::CreateFromDirectory(
    $sourcePath,
    $tempPath,
    [System.IO.Compression.CompressionLevel]::Optimal,
    $false
)

Move-Item -LiteralPath $tempPath -Destination $destinationPath -Force

$archive = [System.IO.Compression.ZipFile]::OpenRead($destinationPath)
try {
    $entries = $archive.Entries.Count
}
finally {
    $archive.Dispose()
}

$sizeMb = [math]::Round((Get-Item -LiteralPath $destinationPath).Length / 1MB, 1)
Write-Host "app.zip: $entries entries, $sizeMb MB -> $destinationPath"
