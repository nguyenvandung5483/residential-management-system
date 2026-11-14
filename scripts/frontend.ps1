param([ValidateSet('install', 'dev', 'build', 'typecheck', 'preview', 'test:format')][string]$Task = 'dev')
. "$PSScriptRoot/common.ps1"
Initialize-ProjectTools
Push-Location (Join-Path $ProjectRoot 'frontend')
try {
    if ($Task -eq 'install') { & npm.cmd ci } else { & npm.cmd run $Task }
    if ($LASTEXITCODE -ne 0) { throw "Frontend task '$Task' failed" }
} finally { Pop-Location }
