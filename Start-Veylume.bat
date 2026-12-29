@echo off
cd /d "%~dp0"
if not exist ".env" (
  powershell -ExecutionPolicy Bypass -File "%~dp0setup.ps1"
) else if not exist "backend\target\backend-0.0.1-SNAPSHOT.jar" (
  powershell -ExecutionPolicy Bypass -File "%~dp0setup.ps1"
)
start "" "http://localhost:8080"
powershell -ExecutionPolicy Bypass -File "%~dp0start.ps1"
