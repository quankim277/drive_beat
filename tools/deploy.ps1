<#
.SYNOPSIS
  Build (optional), install and launch DriveBeat on the connected box.
  Installs the optimized release build; -DebugBuild installs the debug one (3x slower to open, has DB Probe).
  Both use the same key, so switching keeps data and permissions.
.EXAMPLE
  .\tools\deploy.ps1
  .\tools\deploy.ps1 -SkipBuild
  .\tools\deploy.ps1 -Serial 4e982bb5

  Google Drive key: after installing, the service-account key is sent straight into the app's
  private storage (never the APK, never /sdcard). Where it comes from, first found wins:
    -DriveKey <path>   |  env DRIVEBEAT_DRIVE_KEY     |  local.properties drivebeat.driveKey
    -DriveFolder <id or folder link>  |  env DRIVEBEAT_DRIVE_FOLDER  |  local.properties drivebeat.driveFolder
  -NoDrive skips it. Keep the key file outside the repo.
#>
param(
    [switch]$SkipBuild,
    [switch]$DebugBuild,
    [string]$Serial = "",
    [string]$DriveKey = "",
    [string]$DriveFolder = "",
    [switch]$NoDrive
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$type = if ($DebugBuild) { "debug" } else { "release" }
$apk = Join-Path $root "app\build\outputs\apk\$type\app-$type.apk"
$pkg = "com.drivebeat.player"
$adbArgs = @()
if ($Serial) { $adbArgs = @("-s", $Serial) }

if (-not $SkipBuild) {
    Push-Location $root
    try {
        & .\gradlew.bat "assemble$type"
        if ($LASTEXITCODE -ne 0) { throw "Gradle build failed ($LASTEXITCODE)" }
    } finally { Pop-Location }
}

if (-not (Test-Path $apk)) { throw "APK not found: $apk" }

& adb @adbArgs install -r $apk
if ($LASTEXITCODE -ne 0) { throw "adb install failed ($LASTEXITCODE)" }

& adb @adbArgs shell am start -W -n "$pkg/.MainActivity"
if ($LASTEXITCODE -ne 0) { throw "launch failed ($LASTEXITCODE)" }

if ($NoDrive) { return }

# local.properties uses Java escaping: "C\:\\Users" means "C:\Users".
function Get-LocalProperty([string]$name) {
    $file = Join-Path $root "local.properties"
    if (-not (Test-Path $file)) { return "" }
    foreach ($line in Get-Content $file) {
        if ($line -match "^\s*$([regex]::Escape($name))\s*=\s*(.*)$") {
            return ($Matches[1].Trim() -replace '\\(.)', '$1')
        }
    }
    return ""
}
function First([string[]]$values) { foreach ($v in $values) { if ($v) { return $v } }; return "" }

$keyPath = First @($DriveKey, $env:DRIVEBEAT_DRIVE_KEY, (Get-LocalProperty "drivebeat.driveKey"))
$folder = First @($DriveFolder, $env:DRIVEBEAT_DRIVE_FOLDER, (Get-LocalProperty "drivebeat.driveFolder"))
if (-not $keyPath) { return }
if (-not (Test-Path $keyPath)) { throw "Drive key not found: $keyPath" }
if ($folder -match "folders/([A-Za-z0-9_-]+)") { $folder = $Matches[1] }

# Base64 keeps the JSON's quotes and line breaks intact through adb shell. The key is never printed.
$b64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path $keyPath)))
$extra = @("--es", "key_b64", $b64)
if ($folder) { $extra += @("--es", "folder", $folder) }
$reply = & adb @adbArgs shell am broadcast -n "$pkg/.service.DriveProvisionReceiver" @extra
$result = ($reply | Select-String "data=") -replace '.*data="?([^"]*)"?.*', '$1'
if (-not $result) { $result = "no reply (is the app installed with the receiver?)" }
Write-Output "Drive: $result"
if ($result -notlike "ok*") { throw "Drive setup failed: $result" }
