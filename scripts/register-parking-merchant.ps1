<#
    One-time setup: registers the parking system as a real PSP client (merchant), issues an integration
    key, and prints the PARKING_PSP_MERCHANT_ID / PARKING_PSP_API_SECRET values to paste into the root .env.

    Requires the PSP backend to already be running. Reads PSP_ADMIN_EMAIL / PSP_ADMIN_PASSWORD from the
    repository's root .env file.

    PSP requires absolute HTTPS URLs for the integration (callbackUrl/successUrl/failedUrl/errorUrl), with
    no exception for localhost. -FrontendBaseUrl therefore defaults to https://localhost:4300, which matches
    `ng serve --ssl` (parking/frontend is configured to serve HTTPS by default for exactly this reason).
    callbackUrl is a syntactically-valid but unreachable placeholder by default: the parking backend itself
    doesn't serve HTTPS, so PSP's callback delivery to it will silently fail - this is fine, because the
    parking backend never trusts that callback's body anyway (SessionService.reconcileAndGet always
    re-verifies the status directly with PSP). Pass -CallbackUrl if you stand up a real HTTPS endpoint for it.

    Re-running this script registers a brand new merchant each time (PSP has no "upsert" registration), so
    only run it once and keep the printed credentials - re-running orphans the previous merchant.
#>
param(
    [ValidateSet('CARD', 'QR')]
    [string]$Method = 'CARD',
    [string]$FrontendBaseUrl = 'https://localhost:4300',
    [string]$CallbackUrl = 'https://parking.local.test/api/psp/callback'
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

$merchantName = "Parking sistem $(Get-Date -Format 'yyyyMMddHHmmss')"
$merchantEmail = "parking-merchant-$(Get-Date -Format 'yyyyMMddHHmmss')@example.test"
Write-Host "Registrujem parking sistem kao PSP klijenta ('$merchantName')..."
$registration = Invoke-RestMethod -Method Post -Uri "$baseUrl/api/admin/merchants" -Headers $adminHeaders `
    -ContentType 'application/json' -Body (@{
        name = $merchantName
        email = $merchantEmail
        initialPaymentMethod = $Method
    } | ConvertTo-Json)

Write-Host "Prijava i promena privremene lozinke..."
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
$resultUrl = "$FrontendBaseUrl/result"
$integration = Invoke-RestMethod -Method Post -Uri "$baseUrl/api/merchant/integration" -Headers $merchantHeaders `
    -ContentType 'application/json' -Body (@{
        callbackUrl = $CallbackUrl
        successUrl = $resultUrl
        failedUrl = $resultUrl
        errorUrl = $resultUrl
    } | ConvertTo-Json)

Write-Host ""
Write-Host "Upisi sledece vrednosti u koreni .env, pa restartuj parking/backend:"
Write-Host "PARKING_PSP_MERCHANT_ID=$($integration.integration.apiKeyId)"
Write-Host "PARKING_PSP_API_SECRET=$($integration.apiSecret)"
Write-Host ""
Write-Host "(Merchant lozinka je sacuvana samo u ovoj sesiji skripte - nije potrebna za rad parking sistema.)"
