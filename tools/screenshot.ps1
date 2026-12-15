<#
.SYNOPSIS
  Capture a PNG screenshot from the box into docs\screens\<Name>.png.
.EXAMPLE
  .\tools\screenshot.ps1 -Name phase0-launch
#>
param(
    [Parameter(Mandatory = $true)][string]$Name,
    [string]$Serial = ""
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$dir = Join-Path $root "docs\screens"
New-Item -ItemType Directory -Force $dir | Out-Null
$adbArgs = @()
if ($Serial) { $adbArgs = @("-s", $Serial) }

# Pull via a temp file on device: PowerShell 5.1 pipes would corrupt binary exec-out output.
$remote = "/data/local/tmp/drivebeat_screen.png"
& adb @adbArgs shell screencap -p $remote
& adb @adbArgs pull $remote (Join-Path $dir "$Name.png") | Out-Null
& adb @adbArgs shell rm $remote
Write-Output (Join-Path $dir "$Name.png")
