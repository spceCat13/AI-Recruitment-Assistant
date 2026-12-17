@echo off
setlocal
cd /d "%~dp0"
if not exist "backend\gradlew.bat" goto :bad
if not exist "frontend\package-lock.json" goto :bad
set "VITE_DEMO_MODE=false"
set "VITE_API_BASE_URL=/api"
pushd frontend
call npm.cmd ci --no-audit --no-fund
if errorlevel 1 goto :fail
call npm.cmd run build
if errorlevel 1 goto :fail
popd
pushd backend
call gradlew.bat bootJar
if errorlevel 1 goto :fail
popd
echo Build complete. Run start.bat
pause
exit /b 0
:fail
popd
echo Build failed. Check the first error above.
pause
exit /b 1
:bad
echo Extract the files in the repository root next to backend, ai and frontend.
pause
exit /b 1
