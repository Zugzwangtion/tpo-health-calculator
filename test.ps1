$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    & './build.ps1'
    javac -encoding UTF-8 -cp build/classes -d build/tests tests/CalculatorTest.java
    if ($LASTEXITCODE -ne 0) { throw 'Test compilation failed.' }
    java -cp 'build/classes;build/tests' CalculatorTest
    if ($LASTEXITCODE -ne 0) { throw 'Tests failed.' }
} finally { Pop-Location }
