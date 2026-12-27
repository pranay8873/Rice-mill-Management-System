# run-newman.ps1
# PowerShell script to run Newman API tests for Rice Mill Management System

param(
    [string]$EnvironmentFile = "postman/globals/Ricemill project.postman_environment.json",
    [string]$CollectionFile = "postman/globals/Ricemill project.postman_collection.json",
    [string]$ReportDir = "postman/reports",
    [string]$Folder = "",
    [switch]$GenerateJUnit
)

# 1. Check whether backend is running
Write-Host "Checking if backend is running on port 8080..." -ForegroundColor Cyan
$backendRunning = $false
try {
    $response = Invoke-WebRequest -Uri "http://localhost:8080/api/v1/auth/me" -Method GET -TimeoutSec 5 -ErrorAction SilentlyContinue
    $backendRunning = $true
} catch {
    # 401 is expected (no token), but means server is running
    if ($_.Exception.Response -and $_.Exception.Response.StatusCode.value__ -eq 401) {
        $backendRunning = $true
    }
}

if (-not $backendRunning) {
    Write-Host "Backend is not running on port 8080. Start the Spring Boot application first." -ForegroundColor Red
    exit 1
}
Write-Host "Backend is running." -ForegroundColor Green

# 2. Ensure report directory exists
if (-not (Test-Path $ReportDir)) {
    New-Item -ItemType Directory -Path $ReportDir -Force | Out-Null
}

# 3. Read credentials from local environment variables (never hardcoded)
$envUsername = $env:RICEMILL_USERNAME
$envPassword = $env:RICEMILL_PASSWORD
if (-not $envUsername) { $envUsername = $env:RICEMILL_USER }
if (-not $envPassword) { $envPassword = $env:RICEMILL_PASS }

$timestamp = Get-Date -Format "yyyy-MM-dd_HH-mm-ss"
$cliReport = Join-Path $ReportDir "newman-cli-$timestamp.txt"

# 4. Safety check: remind operator that write tests must target isolated ricemill_test only
if ($Folder -eq "Workflow Audit (E2E)") {
    Write-Host "WARNING: Running destructive/write workflow audit folder. Ensure backend runs with SPRING_PROFILES_ACTIVE=test against ricemill_test ONLY." -ForegroundColor Yellow
}

# 5. Build Newman arguments
$newmanArgs = @(
    "run", $CollectionFile,
    "-e", $EnvironmentFile,
    "--reporters", "cli",
    "--reporter-cli-export", $cliReport
)

if ($Folder) {
    $newmanArgs += "--folder"
    $newmanArgs += $Folder
}

# Inject credentials from environment variables without printing them
if ($envUsername) {
    $newmanArgs += "--env-var"
    $newmanArgs += "username=$envUsername"
}
if ($envPassword) {
    $newmanArgs += "--env-var"
    $newmanArgs += "password=$envPassword"
}

if ($GenerateJUnit) {
    $junitReport = Join-Path $ReportDir "newman-junit-$timestamp.xml"
    # replace reporters value
    $idx = [Array]::IndexOf($newmanArgs, "cli")
    # find the reporters entry: --reporters cli
    for ($i = 0; $i -lt $newmanArgs.Count; $i++) {
        if ($newmanArgs[$i] -eq "--reporters") {
            $newmanArgs[$i+1] = "cli,junit"
        }
    }
    $newmanArgs += "--reporter-junit-export"
    $newmanArgs += $junitReport
}

Write-Host "Running Newman collection..." -ForegroundColor Cyan
Write-Host "Command: npx newman run <collection> -e <environment> [credentials from env vars]" -ForegroundColor Gray

# Run Newman using the assembled arguments (preserves -GenerateJUnit handling)
& npx newman @newmanArgs

$exitCode = $LASTEXITCODE

# 5. Report results
if ($exitCode -eq 0) {
    Write-Host "All tests passed." -ForegroundColor Green
} else {
    Write-Host "Some tests failed. Check report at: $cliReport" -ForegroundColor Red
}

Write-Host "CLI report saved to: $cliReport" -ForegroundColor Cyan
if ($GenerateJUnit) {
    Write-Host "JUnit report saved to: $junitReport" -ForegroundColor Cyan
}

exit $exitCode