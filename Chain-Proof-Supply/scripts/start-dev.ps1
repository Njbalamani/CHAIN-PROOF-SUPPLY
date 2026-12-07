param(
    [string]$Maven = "mvn"
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot

Write-Host "Starting ChainProof backend (dev profile, H2)..." -ForegroundColor Cyan
$backend = Start-Process -FilePath $Maven -ArgumentList "spring-boot:run" `
    -WorkingDirectory (Join-Path $root "backend") -PassThru

Write-Host "Starting ChainProof frontend (Vite dev server)..." -ForegroundColor Cyan
$frontend = Start-Process -FilePath "npm.cmd" -ArgumentList "run", "dev" `
    -WorkingDirectory (Join-Path $root "frontend") -PassThru

Write-Host ""
Write-Host "Backend:  http://localhost:8080  (API base /api)" -ForegroundColor Green
Write-Host "Frontend: http://localhost:5173" -ForegroundColor Green
Write-Host "Swagger:  http://localhost:8080/swagger-ui.html" -ForegroundColor Green
Write-Host ""
Write-Host "Backend PID $($backend.Id), Frontend PID $($frontend.Id). Press Ctrl+C to stop this launcher;"
Write-Host "stop the child processes with: Stop-Process -Id $($backend.Id),$($frontend.Id)"
