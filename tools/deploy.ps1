<#
.SYNOPSIS
  Build (optional), install and launch DriveBeat on the connected box.
  Installs the optimized release build; -DebugBuild installs the debug one (3x slower to open, has DB Probe).
  Both use the same key, so switching keeps data and permissions.
.EXAMPLE
  .\tools\deploy.ps1
  .\tools\deploy.ps1 -SkipBuild
  .\tools\deploy.ps1 -Serial 4e982bb5
#>
param(
    [switch]$SkipBuild,
    [switch]$DebugBuild,
    [string]$Serial = ""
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
