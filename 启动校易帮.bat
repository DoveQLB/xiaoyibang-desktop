@echo off
chcp 65001 >nul
cd /d "%~dp0"
where javaw >nul 2>nul
if errorlevel 1 (
  echo 未找到 Java。请安装 JDK/JRE 11 或更高版本后再双击本文件。
  pause
  exit /b 1
)
start "" javaw -jar "dist\校易帮-桌面版-1.0.0.jar"
