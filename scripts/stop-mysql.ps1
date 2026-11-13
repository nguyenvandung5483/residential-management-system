. "$PSScriptRoot/common.ps1"
if (-not (Test-LocalPort 3307)) { Write-Output 'MySQL is not running on port 3307.'; return }
$local = Join-Path $ProjectRoot '.local/mysql'
$pidFile = Join-Path $local 'mysql.pid'
if (-not (Test-Path -LiteralPath $pidFile)) { throw 'No project PID file; refusing to stop another MySQL server' }
$serverProcessId = [int](Get-Content -LiteralPath $pidFile -Raw).Trim()
$serverProcess = Get-Process -Id $serverProcessId -ErrorAction SilentlyContinue
if (-not $serverProcess -or $serverProcess.Path -ne (Join-Path $MySqlDirectory 'bin/mysqld.exe')) { throw 'The running server does not belong to this project' }
& (Join-Path $MySqlDirectory 'bin/mysqladmin.exe') "--defaults-extra-file=$(Join-Path $local 'client-root.ini')" shutdown
if ($LASTEXITCODE -ne 0) { throw 'MySQL shutdown failed' }
Write-Output 'Project MySQL stopped.'
