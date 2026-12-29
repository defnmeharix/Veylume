# Veylume — Daily Launcher (Windows PowerShell)
$ErrorActionPreference = "Stop"

if (-not (Test-Path ".env")) {
    Write-Host "Missing .env file. Run .\setup.ps1 first." -ForegroundColor Red
    exit 1
}

Get-Content ".env" | ForEach-Object {
    if ($_ -match "^\s*([^#][^=]*)=(.*)$") {
        [Environment]::SetEnvironmentVariable($matches[1].Trim(), $matches[2].Trim(), "Process")
    }
}

$root = (Get-Location).Path -replace "\\", "/"
$env:SPRING_WEB_RESOURCES_STATIC_LOCATIONS = "classpath:/static/,file:$root/frontend/dist/"
if (-not $env:FRAUDGPT_CORS_ALLOWED_ORIGINS) {
    $env:FRAUDGPT_CORS_ALLOWED_ORIGINS = "http://localhost:8080,http://127.0.0.1:8080,http://localhost:5173"
}
if (-not $env:FRAUDGPT_AUTH_COOKIE_SECURE) {
    $env:FRAUDGPT_AUTH_COOKIE_SECURE = "false"
}

Write-Host "Starting Veylume on http://localhost:8080 (Ctrl+C to stop)" -ForegroundColor Green
java -jar "backend/target/backend-0.0.1-SNAPSHOT.jar"
