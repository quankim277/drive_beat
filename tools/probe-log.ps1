<#
.SYNOPSIS
  Pull the Phase 0b probe log (files/probe.log) from the box into docs\poc\logs\.
.EXAMPLE
  .\tools\probe-log.ps1
  .\tools\probe-log.ps1 -Clear     # pull, then delete the log on the device
#>
param([switch]$Clear, [string]$Serial = "")

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$dir = Join-Path $root "docs\poc\logs"
New-Item -ItemType Directory -Force $dir | Out-Null
$adbArgs = @()
if ($Serial) { $adbArgs = @("-s", $Serial) }

# Song titles are Vietnamese: decode adb output as UTF-8.
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$out = Join-Path $dir ("probe-" + (Get-Date -Format "yyyyMMdd-HHmmss") + ".log")
$text = & adb @adbArgs exec-out run-as com.drivebeat.player cat files/probe.log
[System.IO.File]::WriteAllLines($out, [string[]]$text, (New-Object System.Text.UTF8Encoding $false))
if ($Clear) { & adb @adbArgs shell run-as com.drivebeat.player rm files/probe.log }
Write-Output $out
