@echo off
setlocal
cd /d "%~dp0"
curl.exe --silent --fail --max-time 5 http://127.0.0.1:8080/api/auth/csrf >nul || (echo Start Hireville first and wait for OPEN & pause & exit /b 1)
echo Anyone with this URL can use the test account. Use fictional data only.
if exist "%~dp0cloudflared.exe" (
 "%~dp0cloudflared.exe" tunnel --url http://127.0.0.1:8080
) else (
 where cloudflared >nul 2>nul || (
   echo Install cloudflared with this command in PowerShell, then reopen this file:
   echo winget install --id Cloudflare.cloudflared -e
   echo Or save cloudflared.exe next to share.bat.
   pause
   exit /b 1
 )
 cloudflared tunnel --url http://127.0.0.1:8080
)
pause
