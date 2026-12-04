param([switch]$NoBrowser)
. "$PSScriptRoot/common.ps1"
Initialize-ProjectTools
Import-LocalEnvironment
if (-not (Test-Path -LiteralPath (Join-Path $NodeDirectory 'node.exe'))) { throw 'Node portable is missing. Run scripts/setup-local.ps1 first.' }
if (-not (Test-Path -LiteralPath (Join-Path $ProjectRoot 'frontend/node_modules/vite/bin/vite.js'))) { throw 'Frontend dependencies are missing. Run scripts/frontend.ps1 -Task install first.' }
& "$PSScriptRoot/start-mysql.ps1"
$logDirectory = Join-Path $ProjectRoot '.local'
New-Item -ItemType Directory -Path $logDirectory -Force | Out-Null
function Find-FreePort([int]$Start) {
    for ($candidate = $Start; $candidate -lt $Start + 50; $candidate++) {
        if (-not (Test-LocalPort $candidate)) { return $candidate }
    }
    throw "No available port starting at $Start"
}
function Wait-Server([string]$Url, $Process, [int]$Seconds, [string]$LogPrefix) {
    $deadline = (Get-Date).AddSeconds($Seconds)
    while ((Get-Date) -lt $deadline) {
        $Process.Refresh()
        if ($Process.HasExited) { throw "Server exited. Read $logDirectory/$LogPrefix.log and $logDirectory/$LogPrefix-error.log" }
        try {
            if ((Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 2).StatusCode -eq 200) { return }
        } catch {}
        Start-Sleep -Milliseconds 500
    }
    throw "Server did not start: $Url. Read logs in $logDirectory"
}
$backendPort = Find-FreePort 8080
$frontendPort = Find-FreePort 5173
$env:API_PROXY_TARGET = "http://127.0.0.1:$backendPort"
$backend = $null
$frontend = $null
try {
    Write-Host "Starting backend on port $backendPort..."
    $env:SPRING_APPLICATION_JSON = '{"server":{"port":' + $backendPort + '}}'
    $backend = Start-Process powershell.exe -ArgumentList '-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', ('"' + (Join-Path $PSScriptRoot 'backend.ps1') + '"'), '-Task', 'dev' -WorkingDirectory $ProjectRoot -WindowStyle Hidden -PassThru -RedirectStandardOutput "$logDirectory/start-backend.log" -RedirectStandardError "$logDirectory/start-backend-error.log"
    Wait-Server "http://127.0.0.1:$backendPort/api/health" $backend 180 'start-backend'
    Write-Host "Starting frontend on port $frontendPort..."
    $frontend = Start-Process (Join-Path $NodeDirectory 'node.exe') -ArgumentList 'node_modules/vite/bin/vite.js', '--host', '127.0.0.1', '--port', $frontendPort -WorkingDirectory (Join-Path $ProjectRoot 'frontend') -WindowStyle Hidden -PassThru -RedirectStandardOutput "$logDirectory/start-frontend.log" -RedirectStandardError "$logDirectory/start-frontend-error.log"
    $url = "http://127.0.0.1:$frontendPort"
    Wait-Server $url $frontend 30 'start-frontend'
    Write-Host "BlueMoon: $url"
    Write-Host "Backend: http://127.0.0.1:$backendPort"
    Write-Host "Logs: $logDirectory/start-*.log"
    if (-not $NoBrowser) { Start-Process $url }
} catch {
    Write-Host "BlueMoon startup failed: $($_.Exception.Message)" -ForegroundColor Red
    foreach ($log in @('start-backend.log', 'start-backend-error.log', 'start-frontend-error.log')) {
        $path = Join-Path $logDirectory $log
        if (Test-Path -LiteralPath $path) {
            Write-Host "--- $log (last 15 lines) ---"
            Get-Content -LiteralPath $path -Tail 15
        }
    }
    foreach ($owned in @($frontend, $backend)) {
        if ($null -ne $owned -and -not $owned.HasExited) {
            & taskkill.exe /PID $owned.Id /T /F 2>$null | Out-Null
        }
    }
    throw
}
