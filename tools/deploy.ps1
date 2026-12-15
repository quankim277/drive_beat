<#
.SYNOPSIS
  Build (optional), install and launch DriveBeat debug on the connected box.
.EXAMPLE
  .\tools\deploy.ps1
  .\tools\deploy.ps1 -SkipBuild
  .\tools\deploy.ps1 -Serial 4e982bb5
#>
param(
    [switch]$SkipBuild,
    [string]$Serial = ""
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$apk = Join-Path $root "app\build\outputs\apk\debug\app-debug.apk"
$pkg = "com.drivebeat.player"
$adbArgs = @()
if ($Serial) { $adbArgs = @("-s", $Serial) }

if (-not $SkipBuild) {
    Push-Location $root
    try {
        & .\gradlew.bat assembleDebug
        if ($LASTEXITCODE -ne 0) { throw "Gradle build failed ($LASTEXITCODE)" }
    } finally { Pop-Location }
}

if (-not (Test-Path $apk)) { throw "APK not found: $apk" }

& adb @adbArgs install -r $apk
if ($LASTEXITCODE -ne 0) { throw "adb install failed ($LASTEXITCODE)" }

& adb @adbArgs shell am start -W -n "$pkg/.MainActivity"
if ($LASTEXITCODE -ne 0) { throw "launch failed ($LASTEXITCODE)" }
