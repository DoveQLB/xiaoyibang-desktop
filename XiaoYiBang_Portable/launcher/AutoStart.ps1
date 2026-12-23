param(
    [ValidateSet("Install", "Remove", "Status")]
    [string]$Action = "Status"
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
$startup = [Environment]::GetFolderPath("Startup")
$linkPath = Join-Path $startup "XiaoYiBang-Portable.lnk"

if ($Action -eq "Remove") {
    if (Test-Path -LiteralPath $linkPath) {
        Remove-Item -LiteralPath $linkPath -Force
        Write-Output "XiaoYiBang portable auto-start has been removed."
    } else {
        Write-Output "XiaoYiBang portable auto-start was not installed."
    }
    exit 0
}

if ($Action -eq "Status") {
    if (Test-Path -LiteralPath $linkPath) {
        Write-Output "XiaoYiBang portable auto-start is installed."
        exit 0
    }
    Write-Output "XiaoYiBang portable auto-start is not installed."
    exit 1
}

$entry = Get-ChildItem -LiteralPath $root -File -Filter "*.vbs" |
    Where-Object { $_.Name -notmatch "^start-local" } |
    Sort-Object Name |
    Select-Object -First 1

if ($null -eq $entry) {
    throw "The portable launcher VBS entry was not found."
}

$wscript = Join-Path $env:SystemRoot "System32\wscript.exe"
$shell = New-Object -ComObject WScript.Shell
$shortcut = $shell.CreateShortcut($linkPath)
$shortcut.TargetPath = $wscript
$shortcut.Arguments = "`"" + $entry.FullName + "`""
$shortcut.WorkingDirectory = $root
$shortcut.WindowStyle = 7
$shortcut.Description = "XiaoYiBang portable one-click launcher"
$shortcut.Save()
Write-Output "XiaoYiBang portable auto-start is installed."
Write-Output "Shortcut: $linkPath"
