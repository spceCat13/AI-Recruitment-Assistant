@echo off
setlocal
cd /d "%~dp0"
if not exist "frontend\dist\index.html" goto :build
if not exist "backend\build\libs\ai-recruit-backend-0.0.1-SNAPSHOT.jar" goto :build
python -u start.py
pause
exit /b
:build
echo Run build.bat first. See RUN-HIREVILLE.md
pause
exit /b 1
