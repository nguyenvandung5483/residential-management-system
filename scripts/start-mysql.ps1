. "$PSScriptRoot/common.ps1"
$local = Join-Path $ProjectRoot '.local/mysql'
$serverConfig = Join-Path $local 'my.ini'
$clientConfig = Join-Path $local 'client-root.ini'
$mysqld = Join-Path $MySqlDirectory 'bin/mysqld.exe'
if (-not (Test-Path -LiteralPath $serverConfig)) { throw 'Run scripts/setup-local.ps1 first' }
if (-not (Test-Path -LiteralPath $clientConfig)) { throw 'Project MySQL client configuration is missing. Run scripts/setup-local.ps1 first.' }
if (-not (Test-Path -LiteralPath $mysqld)) { throw 'MySQL portable is missing. Run scripts/setup-local.ps1 first.' }
if (Test-LocalPort 3307) {
    $pidFile = Join-Path $local 'mysql.pid'
    if (-not (Test-Path -LiteralPath $pidFile)) { throw 'Port 3307 is occupied by another server' }
    $serverProcessId = [int](Get-Content -LiteralPath $pidFile -Raw).Trim()
    $serverProcess = Get-Process -Id $serverProcessId -ErrorAction SilentlyContinue
    if (-not $serverProcess -or $serverProcess.Path -ne $mysqld) { throw 'Port 3307 does not belong to this project MySQL' }
    Wait-ProjectMySqlReady -ServerProcess $serverProcess
    Write-Output 'Project MySQL is already running on port 3307.'
    return
}
$process = Start-Process -FilePath $mysqld -ArgumentList "--defaults-file=`"$serverConfig`"" -WindowStyle Hidden -PassThru
Wait-ProjectMySqlReady -ServerProcess $process
Write-Output 'Project MySQL started on port 3307 and accepts queries.'
