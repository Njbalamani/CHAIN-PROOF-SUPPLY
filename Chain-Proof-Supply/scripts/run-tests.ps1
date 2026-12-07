param(
    [string]$Maven = "mvn"
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot

Write-Host "Running backend test suite..." -ForegroundColor Cyan
Push-Location (Join-Path $root "backend")
try {
    & $Maven test
    if ($LASTEXITCODE -ne 0) { throw "Backend tests failed" }
}
finally {
    Pop-Location
}

Write-Host "Running frontend TypeScript check..." -ForegroundColor Cyan
& npm.cmd --prefix (Join-Path $root "frontend") run lint
if ($LASTEXITCODE -ne 0) { throw "Frontend type check failed" }

Write-Host "All checks passed." -ForegroundColor Green
