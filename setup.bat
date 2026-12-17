@echo off
setlocal
cd /d "%~dp0"
where python >nul || (echo Python 3.10+ required & pause & exit /b 1)
where java >nul || (echo Java 21 required & pause & exit /b 1)
python --version
java -version
echo Java and React are already built. Installing optional FastAPI packages.
python -m venv ai\.venv || (pause & exit /b 1)
ai\.venv\Scripts\python.exe -m pip install -r ai\requirements.txt
if errorlevel 1 (
 echo No FastAPI. You can still run start.bat using the built-in Python server.
) else (
 echo ok>ai\.venv\installed
 echo FastAPI ready. Run start.bat.
)
pause
