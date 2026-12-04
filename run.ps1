param([int]$Port = 8080)
$ErrorActionPreference = 'Stop'
& "$PSScriptRoot/build.ps1"
if (-not $?) { throw 'Build failed.' }
Push-Location $PSScriptRoot
try {
    java -jar build/health-calculator.jar $Port
    if ($LASTEXITCODE -ne 0) { throw 'Server exited with an error.' }
} finally { Pop-Location }
