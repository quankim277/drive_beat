<#
.SYNOPSIS
  Read-only health report of DriveBeat on the box: run it after a drive, before rebooting.
  Android keeps crash reports across reboots; the newest exit reasons can be lost by one.
#>
param([string]$Serial = "")

$pkg = "com.drivebeat.player"
$adbArgs = @()
if ($Serial) { $adbArgs = @("-s", $Serial) }
function Invoke-Box([string]$cmd) { & adb @adbArgs shell $cmd }

"== Build"
Invoke-Box "dumpsys package $pkg | grep -E 'versionName|lastUpdateTime|flags=\['"
"== Uptime"
Invoke-Box "uptime"
"== Running services"
Invoke-Box "dumpsys activity services $pkg | grep -E 'ServiceRecord|isForeground|createTime'"
"== Memory (KB)"
Invoke-Box "dumpsys meminfo $pkg | grep 'TOTAL PSS'"
"== Why the process ended (newest first)"
Invoke-Box "dumpsys activity exit-info $pkg | grep -E 'timestamp|reason=' | head -20"
"== Crash and freeze reports"
$reports = Invoke-Box "dumpsys dropbox --print data_app_crash; dumpsys dropbox --print data_app_anr"
$hits = $reports | Select-String -SimpleMatch "Process: $pkg" -Context 1, 14
if ($hits) { $hits | Select-Object -Last 3 | ForEach-Object { $_.ToString() } } else { "none" }
