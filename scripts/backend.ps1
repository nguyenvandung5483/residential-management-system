param([ValidateSet('dev', 'test', 'build')][string]$Task = 'dev')
. "$PSScriptRoot/common.ps1"
Initialize-ProjectTools
Import-LocalEnvironment
Push-Location (Join-Path $ProjectRoot 'backend')
try {
    $repositoryArgument = '-Dmaven.repo.local=' + (Join-Path $ProjectRoot '.cache/m2')
    switch ($Task) {
        'dev' { & .\mvnw.cmd $repositoryArgument spring-boot:run }
        'test' { & .\mvnw.cmd $repositoryArgument test }
        'build' { & .\mvnw.cmd $repositoryArgument verify }
    }
    if ($LASTEXITCODE -ne 0) { throw "Backend task '$Task' failed" }
} finally { Pop-Location }
