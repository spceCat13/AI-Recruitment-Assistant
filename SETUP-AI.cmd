@echo off
setlocal
cd /d "%~dp0"
where ollama >nul 2>nul || (echo Install Ollama first & pause & exit /b 1)
call setup.bat
if not exist ai\.venv\installed exit /b 1
if not defined OLLAMA_MODEL set "OLLAMA_MODEL=qwen2.5:7b"
ollama pull "%OLLAMA_MODEL%"
pause
