param(
    [string]$Maven = "mvn"
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot

Write-Host "Building backend jar..." -ForegroundColor Cyan
& $Maven -q -DskipTests package
if ($LASTEXITCODE -ne 0) { throw "Backend build failed" }

Write-Host "Installing frontend dependencies..." -ForegroundColor Cyan
& npm.cmd --prefix (Join-Path $root "frontend") install
if ($LASTEXITCODE -ne 0) { throw "npm install failed" }

Write-Host "Building frontend bundle..." -ForegroundColor Cyan
& npm.cmd --prefix (Join-Path $root "frontend") run build
if ($LASTEXITCODE -ne 0) { throw "Frontend build failed" }

Write-Host ""
Write-Host "Backend jar: frontend/dist: build complete." -ForegroundColor Green
Write-Host "  backend\target\chainproof-backend.jar"
Write-Host "  frontend\dist"
