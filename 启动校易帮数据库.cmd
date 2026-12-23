@echo off
chcp 65001 >nul
cd /d "%~dp0"
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0tools\start-local-mysql8.ps1" -OpenNavicat
if errorlevel 1 (
  echo.
  echo 数据库启动失败，请查看 database\local-mysql8\logs\ 下的日志。
  pause
  exit /b 1
)
echo.
echo 校易帮 MySQL 8 已启动：127.0.0.1:3306 / xiaoyibang
echo 请在 Navicat 中打开“校易帮 MySQL8”连接。
timeout /t 3 /nobreak >nul
