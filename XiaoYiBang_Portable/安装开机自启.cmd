@echo off
chcp 65001 >nul
cd /d "%~dp0"
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0launcher\AutoStart.ps1" -Action Install
echo.
echo 已安装。以后登录 Windows 会自动启动校易帮。
pause
