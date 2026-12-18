<#
.SYNOPSIS
  Phase 7a: drive the Google Drive sync on the box from the laptop (debug build only).
.EXAMPLE
  .\tools\drive-probe.ps1 -Key C:\path\outside\repo\key.json   # import the service-account key
  .\tools\drive-probe.ps1 folders                               # list folders shared with it
  .\tools\drive-probe.ps1 use -Id <folderId>                    # choose the folder
  .\tools\drive-probe.ps1 sync                                  # run one sync and wait for the result
  .\tools\drive-probe.ps1 status | reset
#>
param(
    [Parameter(Position = 0)][ValidateSet("key", "folders", "use", "sync", "status", "reset")][string]$Do = "status",
    [string]$Key = "",
    [string]$Id = "",
    [string]$Serial = ""
)

$ErrorActionPreference = "Stop"
$adbArgs = @()
if ($Serial) { $adbArgs = @("-s", $Serial) }
$pkg = "com.drivebeat.player"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

if ($Key) {
    # The key goes through adb's stdin into app-private storage: it never lands on shared storage.
    if (-not (Test-Path $Key)) { throw "Key file not found" }
    $Do = "key"
    $tmp = "/data/local/tmp/db-key-$(Get-Random).json"
    & adb @adbArgs push $Key $tmp | Out-Null
    try {
        & adb @adbArgs shell "run-as $pkg sh -c 'cat $tmp > files/drive-key-import.json'"
    } finally {
        & adb @adbArgs shell rm -f $tmp
    }
}

& adb @adbArgs logcat -c
$extra = @()
if ($Id) { $extra = @("--es", "id", $Id) }
& adb @adbArgs shell am broadcast -n "$pkg/.probe.DriveProbe" --es do $Do @extra | Out-Null

# Every command ends with an "end" line; a sync can take many minutes.
$deadline = (Get-Date).AddMinutes(60)
$seen = 0
while ((Get-Date) -lt $deadline) {
    Start-Sleep -Seconds 2
    $lines = @(& adb @adbArgs logcat -d -s DBDrive:I -v brief | Where-Object { $_ -match "DBDrive" })
    if ($lines.Count -gt $seen) {
        $lines[$seen..($lines.Count - 1)] | ForEach-Object { Write-Output $_ }
        $seen = $lines.Count
    }
    if ($lines -match ": end\s*$") { break }
}
