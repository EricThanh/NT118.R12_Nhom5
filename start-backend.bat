@echo off
setlocal
cd /d "%~dp0backend" || exit /b 1
call ensure-deps.bat
if errorlevel 1 goto failed
node server.js
if not errorlevel 1 exit /b 0
:failed
pause
exit /b 1
