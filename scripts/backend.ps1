param(
    [ValidateSet('dev', 'test', 'build')][string]$Task = 'dev',
    [ValidatePattern('^[A-Za-z_][A-Za-z0-9_]*(,[A-Za-z_][A-Za-z0-9_]*)*$')][string]$TestClass
)
. "$PSScriptRoot/common.ps1"
Initialize-ProjectTools
Import-LocalEnvironment
if ($TestClass -and $Task -ne 'test') { throw '-TestClass is only supported with -Task test' }
Push-Location (Join-Path $ProjectRoot 'backend')
try {
    $repositoryArgument = '-Dmaven.repo.local=' + (Join-Path $ProjectRoot '.cache/m2')
    switch ($Task) {
        'dev' { & .\mvnw.cmd $repositoryArgument spring-boot:run }
        'test' {
            if ($TestClass) { & .\mvnw.cmd $repositoryArgument ('-Dtest=' + $TestClass) test }
            else { & .\mvnw.cmd $repositoryArgument test }
        }
        'build' { & .\mvnw.cmd $repositoryArgument verify }
    }
    if ($LASTEXITCODE -ne 0) { throw "Backend task '$Task' failed" }
} finally { Pop-Location }
