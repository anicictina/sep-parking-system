<#
    Plays the role of a PSP client (e.g. the parking system) end to end:
    registers a merchant, activates its temporary password, issues an integration key,
    initializes a card transaction and prints the checkout URL to open in a browser.

    Requires the PSP backend (and, to actually complete a payment on the checkout page,
    the bank backend) to already be running. Reads PSP_ADMIN_EMAIL / PSP_ADMIN_PASSWORD
    from the repository's root .env file.

    -Method QR subscribes the demo merchant to IPS QR payments instead of cards;
    -Amount / -Currency set the transaction (e.g. -Amount 2.50 -Currency EUR to see the RSD conversion).
#>
param(
    [ValidateSet('CARD', 'QR')]
    [string]$Method = 'CARD',
    [decimal]$Amount = 150,
    [ValidatePattern('^[A-Z]{3}$')]
    [string]$Currency = 'RSD'
)

$ErrorActionPreference = 'Stop'

$repoRoot = Split-Path -Parent $PSScriptRoot
$envFile = Join-Path $repoRoot '.env'
if (-not (Test-Path -LiteralPath $envFile)) {
    throw ".env not found at $envFile. Copy .env.example first."
}

$envValues = @{}
foreach ($line in Get-Content -LiteralPath $envFile) {
    if ($line -match '^\s*([A-Z_][A-Z0-9_]*)=(.*)$') {
        $envValues[$Matches[1]] = $Matches[2]
    }
}

$pspPort = if ($envValues['PSP_HTTP_PORT']) { $envValues['PSP_HTTP_PORT'] } else { '8080' }
$baseUrl = "http://127.0.0.1:$pspPort"

if (-not $envValues['PSP_ADMIN_EMAIL'] -or -not $envValues['PSP_ADMIN_PASSWORD']) {
    throw 'PSP_ADMIN_EMAIL / PSP_ADMIN_PASSWORD are not set in .env.'
}

Write-Host "Prijava super administratora..."
$admin = Invoke-RestMethod -Method Post -Uri "$baseUrl/api/auth/login" -ContentType 'application/json' -Body (@{
    email = $envValues['PSP_ADMIN_EMAIL']
    password = $envValues['PSP_ADMIN_PASSWORD']
} | ConvertTo-Json)
$adminHeaders = @{ Authorization = "Bearer $($admin.accessToken)" }

$merchantName = "Demo parking $(Get-Date -Format 'yyyyMMddHHmmss')"
$merchantEmail = "demo-parking-$(Get-Date -Format 'yyyyMMddHHmmss')@example.test"
Write-Host "Registrujem klijenta '$merchantName'..."
$registration = Invoke-RestMethod -Method Post -Uri "$baseUrl/api/admin/merchants" -Headers $adminHeaders `
    -ContentType 'application/json' -Body (@{
        name = $merchantName
        email = $merchantEmail
        initialPaymentMethod = $Method
    } | ConvertTo-Json)

Write-Host "Prijava novog klijenta i promena privremene lozinke..."
$merchantLogin = Invoke-RestMethod -Method Post -Uri "$baseUrl/api/auth/login" -ContentType 'application/json' -Body (@{
    email = $registration.email
    password = $registration.temporaryPassword
} | ConvertTo-Json)

$newPasswordBytes = [byte[]](1..24 | ForEach-Object { Get-Random -Maximum 256 })
$newPassword = [Convert]::ToBase64String($newPasswordBytes) -replace '[+/=]', 'x'
$changed = Invoke-RestMethod -Method Post -Uri "$baseUrl/api/auth/change-password" `
    -Headers @{ Authorization = "Bearer $($merchantLogin.accessToken)" } -ContentType 'application/json' -Body (@{
        currentPassword = $registration.temporaryPassword
        newPassword = $newPassword
    } | ConvertTo-Json)
$merchantHeaders = @{ Authorization = "Bearer $($changed.accessToken)" }

Write-Host "Izdajem integracioni kljuc..."
$integration = Invoke-RestMethod -Method Post -Uri "$baseUrl/api/merchant/integration" -Headers $merchantHeaders `
    -ContentType 'application/json' -Body (@{
        callbackUrl = 'https://example.com/psp/callback'
        successUrl = 'https://example.com/parking/success'
        failedUrl = 'https://example.com/parking/failed'
        errorUrl = 'https://example.com/parking/error'
    } | ConvertTo-Json)

$apiKeyId = $integration.integration.apiKeyId
$apiSecret = $integration.apiSecret
Write-Host "MERCHANT_ID (apiKeyId): $apiKeyId"

$merchantOrderId = [guid]::NewGuid().ToString()
Write-Host "Inicijalizujem transakciju (MERCHANT_ORDER_ID=$merchantOrderId)..."
$initialized = Invoke-RestMethod -Method Post -Uri "$baseUrl/api/payments" -ContentType 'application/json' -Headers @{
    'X-Psp-Merchant-Id' = $apiKeyId
    'X-Psp-Api-Key' = $apiSecret
} -Body (@{
    amount = $Amount
    currency = $Currency
    merchantOrderId = $merchantOrderId
    merchantTimestamp = (Get-Date).ToUniversalTime().ToString('yyyy-MM-ddTHH:mm:ssZ')
} | ConvertTo-Json)

Write-Host ""
Write-Host "Checkout URL (otvori u browseru):"
Write-Host $initialized.checkoutUrl
