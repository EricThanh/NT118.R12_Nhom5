@echo off
setlocal
cd /d "%~dp0" || exit /b 1
call backend\ensure-deps.bat
if errorlevel 1 exit /b 1
node backend\test.js
if errorlevel 1 exit /b 1
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0backend\verify-android.ps1"
exit /b %errorlevel%
