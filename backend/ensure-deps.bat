@echo off
setlocal
cd /d "%~dp0" || exit /b 1
node -e "for(const name of Object.keys(require('./package.json').dependencies)) require(name); new (require('better-sqlite3'))(':memory:').close()" 2>nul
if not errorlevel 1 exit /b 0
call npm ci --ignore-scripts --prefer-offline --no-audit --no-fund --cache .npm-cache
exit /b %errorlevel%
