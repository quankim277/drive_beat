<#
.SYNOPSIS
  Stream logcat for the running DriveBeat process only.
#>
param([string]$Serial = "")

$pkg = "com.drivebeat.player"
$adbArgs = @()
if ($Serial) { $adbArgs = @("-s", $Serial) }

$procId = (& adb @adbArgs shell pidof $pkg).Trim()
if (-not $procId) {
    Write-Error "$pkg is not running. Launch it first (.\tools\deploy.ps1 -SkipBuild)."
    exit 1
}
& adb @adbArgs logcat -v time --pid=$procId
