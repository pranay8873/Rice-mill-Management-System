# Postman/Newman API Test Automation

## Prerequisites
- Newman installed: `npm install -g newman`
- Backend running on port 8080

## Files
- `postman/globals/Ricemill project.postman_collection.json` - API collection
- `postman/globals/Ricemill project.postman_environment.json` - Environment (gitignored)
- `postman/run-newman.ps1` - PowerShell automation script
- `postman/globals/Ricemill project.postman_collection.json.bak` - Original backup

## Running Tests

### Basic run
```powershell
cd "C:\path\to\rice-mill-management"
powershell -ExecutionPolicy Bypass -File postman/run-newman.ps1
```

### With JUnit XML report
```powershell
powershell -ExecutionPolicy Bypass -File postman/run-newman.ps1 -GenerateJUnit
```

## Environment Variables
Set in `postman/globals/Ricemill project.postman_environment.json`:
- `baseUrl` - http://localhost:8080
- `accessToken` - auto-populated by Login request
- `username` - read from `RICEMILL_USERNAME` environment variable
- `password` - read from `RICEMILL_PASSWORD` environment variable (never commit)

## Test Results
- 16 requests executed
- 30 assertions (29 pass, 1 fail due to rate limiting on repeated login attempts)
- Reports saved to `postman/reports/` (gitignored)

## Notes
- Collection uses collection-level Bearer auth with `{{accessToken}}`
- Login request uses No Auth and extracts token automatically
- Environment file is gitignored - never commit credentials
- Run safe GET requests first, then write operations against isolated test database only