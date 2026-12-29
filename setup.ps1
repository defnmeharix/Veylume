# Veylume — One-Command Local Setup (Windows PowerShell)
$ErrorActionPreference = "Stop"

Write-Host "==========================================" -ForegroundColor Green
Write-Host "  Veylume — Private Local AI Setup"
Write-Host "  100% local. Zero cloud. Free forever."
Write-Host "==========================================" -ForegroundColor Green
Write-Host ""
Write-Host "PRIVACY & LOCAL EXECUTION GUARANTEE:" -ForegroundColor Cyan
Write-Host "  - We do NOT connect to OpenAI, NVIDIA, Meta, or any cloud AI server."
Write-Host "  - The entire AI model is downloaded directly onto YOUR computer."
Write-Host "  - All prompts, replies, files, and saved chats stay 100% local."
Write-Host "  - You can pick ANY Ollama model that fits your system's RAM."
Write-Host ""

# 1. Detect System RAM
$ramBytes = (Get-CimInstance Win32_ComputerSystem).TotalPhysicalMemory
$ramGB = [math]::Floor($ramBytes / 1GB)
Write-Host "Detected RAM: $ramGB GB"

if ($ramGB -le 5) {
    $defaultModel = "qwen2.5:0.5b"
    $tier = "4 GB tier — lightweight chat & basic Q&A"
} elseif ($ramGB -le 10) {
    $defaultModel = "qwen2.5:3b"
    $tier = "8 GB tier — fast everyday chat, emails & notes"
} elseif ($ramGB -le 20) {
    $defaultModel = "qwen3.5:4b"
    $tier = "16 GB tier — balanced reasoning, coding & Tamil/English"
} elseif ($ramGB -le 48) {
    $defaultModel = "qwen2.5:14b"
    $tier = "32 GB tier — strong coding, long documents & complex tasks"
} elseif ($ramGB -le 96) {
    $defaultModel = "qwen2.5:32b"
    $tier = "64 GB+ tier — high-capability local reasoning"
} else {
    $defaultModel = "llama3.3:70b"
    $tier = "125 GB+ tier — largest flagship open-weight local models"
}

Write-Host "Recommended:  $defaultModel ($tier)"
Write-Host "Browse all models anytime at: https://ollama.com/library"
$userModel = Read-Host "Use model [$defaultModel]? (Press Enter to accept or type any Ollama model)"
$model = if ([string]::IsNullOrWhiteSpace($userModel)) { $defaultModel } else { $userModel.Trim() }

# 2. Check prerequisites
foreach ($cmd in @("java", "node", "npm")) {
    if (-not (Get-Command $cmd -ErrorAction SilentlyContinue)) {
        Write-Host "MISSING: $cmd is required. Install Java 21 (https://adoptium.net) and Node 18+ (https://nodejs.org)." -ForegroundColor Red
        exit 1
    }
}

# 3. Install Ollama if missing
if (-not (Get-Command ollama -ErrorAction SilentlyContinue)) {
    Write-Host "Ollama is not installed."
    $install = Read-Host "Install Ollama using winget now? [Y/n]"
    if ($install -eq "" -or $install -match "^[Yy]") {
        winget install -e --id Ollama.Ollama
    } else {
        Write-Host "Install Ollama manually from https://ollama.com before running .\start.ps1" -ForegroundColor Yellow
    }
}

# 4. Pull model
if (Get-Command ollama -ErrorAction SilentlyContinue) {
    Write-Host "Downloading full AI model '$model' directly onto YOUR machine..." -ForegroundColor Cyan
    Write-Host "(No cloud API is used — once downloaded, it runs completely offline from your hardware.)"
    ollama pull $model
}

# 5. Generate .env with fresh local secrets
if (-not (Test-Path ".env")) {
    $jwtBytes = New-Object byte[] 48
    $dbBytes = New-Object byte[] 20
    [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($jwtBytes)
    [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($dbBytes)
    $jwtSecret = [Convert]::ToBase64String($jwtBytes)
    $dbPass = ([BitConverter]::ToString($dbBytes) -replace "-", "").ToLower()

    @"
# Auto-generated local secrets — NEVER commit this file.
DB_PASSWORD=$dbPass
FRAUDGPT_JWT_SECRET=$jwtSecret
FRAUDGPT_OLLAMA_MODEL=$model
FRAUDGPT_CORS_ALLOWED_ORIGINS=http://localhost:8080,http://127.0.0.1:8080,http://localhost:5173
FRAUDGPT_AUTH_COOKIE_SECURE=false
"@ | Set-Content -Path ".env" -Encoding UTF8
    Write-Host "Created .env with fresh local secrets."
} else {
    Write-Host "Keeping existing .env file unchanged."
}

# 6. Start PostgreSQL via Docker Compose if available
if (Get-Command docker -ErrorAction SilentlyContinue) {
    try {
        docker info | Out-Null
        Write-Host "Starting local PostgreSQL 17 database (Docker)..."
        docker compose up -d db
    } catch {
        Write-Host "NOTE: Docker Desktop is not running. Start Docker Desktop or configure local PostgreSQL 17." -ForegroundColor Yellow
    }
}

# 7. Build frontend
Write-Host "Building React frontend..."
Push-Location frontend
$env:VITE_BASE_PATH = "/"
$env:VITE_API_BASE_URL = "/api"
npm ci
npm run build
Pop-Location

# 8. Build backend JAR
Write-Host "Building Spring Boot backend..."
Push-Location backend
.\mvnw.cmd package -DskipTests
Pop-Location

Write-Host ""
Write-Host "Setup complete! Run .\start.ps1 and open http://localhost:8080" -ForegroundColor Green
