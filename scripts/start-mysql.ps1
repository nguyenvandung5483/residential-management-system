. "$PSScriptRoot/common.ps1"
$local = Join-Path $ProjectRoot '.local/mysql'
$serverConfig = Join-Path $local 'my.ini'
$clientConfig = Join-Path $local 'client-root.ini'
$mysqld = Join-Path $MySqlDirectory 'bin/mysqld.exe'
$mysqladmin = Join-Path $MySqlDirectory 'bin/mysqladmin.exe'
if (-not (Test-Path -LiteralPath $serverConfig)) { throw 'Run scripts/setup-local.ps1 first' }
if (Test-LocalPort 3307) {
    $pidFile = Join-Path $local 'mysql.pid'
    if (-not (Test-Path -LiteralPath $pidFile)) { throw 'Port 3307 is occupied by another server' }
    $serverProcessId = [int](Get-Content -LiteralPath $pidFile -Raw).Trim()
    $serverProcess = Get-Process -Id $serverProcessId -ErrorAction SilentlyContinue
    if (-not $serverProcess -or $serverProcess.Path -ne $mysqld) { throw 'Port 3307 does not belong to this project MySQL' }
    & $mysqladmin "--defaults-extra-file=$clientConfig" ping --silent
    if ($LASTEXITCODE -ne 0) { throw 'Local MySQL is not ready' }
    Write-Output 'Project MySQL is already running on port 3307.'
    return
}
$process = Start-Process -FilePath $mysqld -ArgumentList "--defaults-file=`"$serverConfig`"" -WindowStyle Hidden -PassThru
for ($attempt = 0; $attempt -lt 40; $attempt++) {
    if ($process.HasExited) { throw "MySQL exited; inspect $local/mysql-error.log" }
    if (Test-LocalPort 3307) { Write-Output 'Project MySQL started on port 3307.'; return }
    Start-Sleep -Milliseconds 500
}
throw 'MySQL did not become ready within 20 seconds'
