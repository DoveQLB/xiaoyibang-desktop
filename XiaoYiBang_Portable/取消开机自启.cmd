@echo off
chcp 65001 >nul
cd /d "%~dp0"
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0launcher\AutoStart.ps1" -Action Remove
echo.
echo 已取消校易帮便携版开机自启。
pause
