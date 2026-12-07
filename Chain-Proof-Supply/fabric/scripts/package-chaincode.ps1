param(
    [string]$Channel = "chainproofchannel",
    [string]$Chaincode = "chainproof",
    [string]$Version = "1.0",
    [string]$Sequence = "1",
    [string]$Label = ""
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$chaincodePath = Join-Path $root "chaincode"
$packagePath = Join-Path $root "$Chaincode.tar.gz"
if (-not $Label) { $Label = "${Chaincode}_$Version" }

if (-not (Get-Command peer -ErrorAction SilentlyContinue)) {
    throw "Fabric 'peer' CLI is not on PATH. Install the Fabric binaries first."
}

Write-Host "Packaging Go chaincode from $chaincodePath..." -ForegroundColor Cyan
& peer lifecycle chaincode package $packagePath --path $chaincodePath --lang golang --label $Label
if ($LASTEXITCODE -ne 0) { throw "Chaincode packaging failed" }

Write-Host "Installing chaincode package..." -ForegroundColor Cyan
& peer lifecycle chaincode install $packagePath
if ($LASTEXITCODE -ne 0) { throw "Chaincode install failed" }

Write-Host "Installed packages:" -ForegroundColor Cyan
& peer lifecycle chaincode queryinstalled

Write-Host ""
Write-Host "Next: approve the definition for each organization and commit it." -ForegroundColor Yellow
Write-Host "       Use the package id printed above with:"
Write-Host "       peer lifecycle chaincode approveformyorg ... --package-id <PACKAGE_ID>"
Write-Host "       peer lifecycle chaincode commit ... --channelID $Channel --name $Chaincode --version $Version --sequence $Sequence"
