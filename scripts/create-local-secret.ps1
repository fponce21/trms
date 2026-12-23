# Creates (or updates) the trms/db secret in the LOCAL fake AWS (Moto on port 4566).
# Run it after: docker compose up -d
# It reads the password from .env so you never type it twice and it never shows on screen.
# Requires nothing but PowerShell: it calls the Secrets Manager API over HTTP like the AWS CLI would.

$ErrorActionPreference = 'Stop'
$root     = Split-Path -Parent $PSScriptRoot
$envFile  = Join-Path $root '.env'
$endpoint = 'http://localhost:4566'
$secretId = 'trms/db'

if (-not (Test-Path $envFile)) { throw ".env not found at $envFile. Copy .env.example to .env first." }

$line = Get-Content $envFile | Where-Object { $_ -match '^POSTGRES_PASSWORD=' } | Select-Object -First 1
if (-not $line) { throw 'POSTGRES_PASSWORD is missing in .env' }
$password = $line.Substring('POSTGRES_PASSWORD='.Length).Trim()
if (-not $password) { throw 'POSTGRES_PASSWORD in .env is empty' }

# The secret value is JSON, the same shape you would store in real AWS Secrets Manager.
$secretJson = @{ username = 'postgres'; password = $password } | ConvertTo-Json -Compress

function Invoke-SecretsManager($target, $body) {
    # Moto accepts any fake credentials; the region in the header must match the app's region.
    $headers = @{
        'X-Amz-Target'  = "secretsmanager.$target"
        'Authorization' = 'AWS4-HMAC-SHA256 Credential=test/20260101/us-west-2/secretsmanager/aws4_request, SignedHeaders=host, Signature=fake'
    }
    Invoke-RestMethod -Method Post -Uri $endpoint -Headers $headers `
        -ContentType 'application/x-amz-json-1.1' -Body ($body | ConvertTo-Json -Compress)
}

try {
    Invoke-SecretsManager 'CreateSecret' @{ Name = $secretId; SecretString = $secretJson } | Out-Null
    Write-Host "Created secret '$secretId' in local fake AWS."
} catch {
    if ($_.ErrorDetails.Message -match 'ResourceExistsException') {
        Invoke-SecretsManager 'PutSecretValue' @{ SecretId = $secretId; SecretString = $secretJson } | Out-Null
        Write-Host "Secret '$secretId' already existed; updated its value."
    } else { throw }
}
