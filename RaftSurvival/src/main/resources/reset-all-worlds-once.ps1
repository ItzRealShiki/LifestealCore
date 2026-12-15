param(
    [Parameter(Mandatory = $true)]
    [string]$ServerRoot
)

$ErrorActionPreference = "Stop"
$root = [System.IO.Path]::GetFullPath($ServerRoot).TrimEnd('\')
$marker = Join-Path $root "plugins\RaftSurvival\all-worlds-reset-0.4.0.done"

if (Test-Path -LiteralPath $marker) {
    Write-Host "The one-time reset has already been completed. No files were changed." -ForegroundColor Green
    exit 0
}

Write-Host ""
Write-Host "This operation permanently deletes every detected Minecraft world folder." -ForegroundColor Red
Write-Host "The main world, Nether, End and extra plugin-created worlds are included." -ForegroundColor Red
Write-Host "Plugins, configuration files and logs are kept." -ForegroundColor Yellow
Write-Host "Make a full backup and stop Paper completely before continuing." -ForegroundColor Yellow
$stopped = Read-Host "Type SERVER IS STOPPED to confirm the server is fully shut down"
if ($stopped -cne "SERVER IS STOPPED") {
    Write-Host "Cancelled. No files were changed." -ForegroundColor Yellow
    exit 2
}

$confirmation = Read-Host "Type DELETE ALL WORLDS to permanently continue"
if ($confirmation -cne "DELETE ALL WORLDS") {
    Write-Host "Cancelled. No files were changed." -ForegroundColor Yellow
    exit 2
}

$rootPrefix = $root + [System.IO.Path]::DirectorySeparatorChar
$levelFiles = Get-ChildItem -LiteralPath $root -Filter "level.dat" -File -Recurse -Force -ErrorAction SilentlyContinue
$directories = @($levelFiles | ForEach-Object { $_.Directory.FullName } | Sort-Object { $_.Length })
$worldDirectories = New-Object System.Collections.Generic.List[string]

foreach ($candidate in $directories) {
    $full = [System.IO.Path]::GetFullPath($candidate).TrimEnd('\')
    if (-not $full.StartsWith($rootPrefix, [System.StringComparison]::OrdinalIgnoreCase)) {
        throw "Refusing path outside the server directory: $full"
    }

    $isNested = $false
    foreach ($parent in $worldDirectories) {
        $parentPrefix = $parent.TrimEnd('\') + [System.IO.Path]::DirectorySeparatorChar
        if ($full.StartsWith($parentPrefix, [System.StringComparison]::OrdinalIgnoreCase)) {
            $isNested = $true
            break
        }
    }

    if (-not $isNested -and -not $worldDirectories.Contains($full)) {
        $worldDirectories.Add($full)
    }
}

Write-Host ""
Write-Host ("Detected world folders: " + $worldDirectories.Count) -ForegroundColor Cyan
foreach ($world in $worldDirectories) {
    Write-Host ("  - " + $world.Substring($rootPrefix.Length))
}

foreach ($world in $worldDirectories) {
    Write-Host ("Deleting " + $world)
    Remove-Item -LiteralPath $world -Recurse -Force
}

$raftData = Join-Path $root "plugins\RaftSurvival"
foreach ($fileName in @("profiles.yml", "teams.yml", "ocean-world-reset-0.3.1.done")) {
    $file = Join-Path $raftData $fileName
    if (Test-Path -LiteralPath $file) {
        Remove-Item -LiteralPath $file -Force
    }
}

New-Item -ItemType Directory -Force -Path $raftData | Out-Null
$now = Get-Date -Format "yyyy-MM-dd HH:mm:ss"
Set-Content -LiteralPath $marker -Value ("RaftSurvival 0.4.0 one-time full world reset completed at " + $now)
Write-Host ""
Write-Host "All detected Minecraft world folders have been deleted." -ForegroundColor Green
Write-Host "The one-time marker was created. This script will not run the reset again." -ForegroundColor Green
Write-Host "Start Paper now. Paper will recreate the default worlds and RaftSurvival will generate its ocean world." -ForegroundColor Green
