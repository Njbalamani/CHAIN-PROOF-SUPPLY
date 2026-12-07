param(
    [string]$BaseUrl = "http://localhost:8080/api",
    [string]$Email = "admin@chainproof.io",
    [string]$Password = "Admin@12345"
)

$ErrorActionPreference = "Stop"

function Invoke-ChainProof {
    param([string]$Method, [string]$Path, [object]$Body, [string]$Token)
    $headers = @{}
    if ($Token) { $headers["Authorization"] = "Bearer $Token" }
    $args = @{ Method = $Method; Uri = "$BaseUrl$Path"; Headers = $headers; TimeoutSec = 15 }
    if ($Body) {
        $args["ContentType"] = "application/json"
        $args["Body"] = ($Body | ConvertTo-Json -Depth 8)
    }
    Invoke-RestMethod @args
}

Write-Host "Signing in..." -ForegroundColor Cyan
$auth = Invoke-ChainProof -Method Post -Path "/auth/login" -Body @{ email = $Email; password = $Password }
$token = $auth.token
Write-Host "Signed in as $($auth.user.fullName) ($($auth.user.roles -join ', '))" -ForegroundColor Green

$dashboard = Invoke-ChainProof -Method Get -Path "/analytics/dashboard" -Token $token
$ledger = Invoke-ChainProof -Method Get -Path "/blockchain/info" -Token $token
$integrity = Invoke-ChainProof -Method Get -Path "/blockchain/integrity" -Token $token

Write-Host ""
Write-Host "Products:        $($dashboard.totalProducts)"
Write-Host "Organizations:   $($dashboard.totalOrganizations)"
Write-Host "Transactions:    $($ledger.transactionCount)"
Write-Host "Ledger mode:     $($ledger.mode)"
Write-Host "Chain integrity: $($integrity.intact) ($($integrity.checkedTransactions) checked)"
