$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    New-Item -ItemType Directory -Force -Path 'build/classes' | Out-Null
    javac -encoding UTF-8 -d build/classes src/health/Calculator.java src/health/Server.java
    if ($LASTEXITCODE -ne 0) { throw 'Java compilation failed.' }
    Copy-Item -LiteralPath 'web' -Destination 'build/classes' -Recurse -Force
    jar --create --file build/health-calculator.jar --main-class health.Server -C build/classes .
    if ($LASTEXITCODE -ne 0) { throw 'JAR packaging failed.' }
    Write-Host 'Built: build/health-calculator.jar'
} finally { Pop-Location }
