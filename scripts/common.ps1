$ErrorActionPreference = 'Stop'
$script:ProjectRoot = Split-Path -Parent $PSScriptRoot
$script:NodeDirectory = Join-Path $script:ProjectRoot '.tools/node-v22.23.5-win-x64'
$script:MySqlDirectory = Join-Path $script:ProjectRoot '.tools/mysql-8.4.13-winx64'

function Import-LocalEnvironment {
    param([string]$Path = (Join-Path $script:ProjectRoot 'backend/.env.local'))
    if (-not (Test-Path -LiteralPath $Path)) { throw 'Missing backend/.env.local. Run scripts/setup-local.ps1 first or copy backend/.env.example and configure it.' }
    foreach ($line in Get-Content -LiteralPath $Path -Encoding UTF8) {
        if ($line -match '^\s*(?:#|$)') { continue }
        if ($line -notmatch '^\s*([A-Za-z_][A-Za-z0-9_]*)=(.*)$') { throw "Invalid environment entry in $Path" }
        $key = $Matches[1]
        $value = $Matches[2].Trim()
        if (($value.StartsWith('"') -and $value.EndsWith('"')) -or ($value.StartsWith("'") -and $value.EndsWith("'"))) {
            $value = $value.Substring(1, $value.Length - 2)
        }
        [Environment]::SetEnvironmentVariable($key, $value, 'Process')
    }
}

function Initialize-ProjectTools {
    if (Test-Path -LiteralPath (Join-Path $script:NodeDirectory 'node.exe')) {
        $env:Path = "$script:NodeDirectory;$env:Path"
    }
    $env:MAVEN_USER_HOME = Join-Path $script:ProjectRoot '.cache/maven'
    $env:npm_config_cache = Join-Path $script:ProjectRoot '.cache/npm'
    $env:npm_config_offline = 'false'
}

function New-LocalPassword {
    $bytes = New-Object byte[] 24
    $random = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $random.GetBytes($bytes) } finally { $random.Dispose() }
    return [Convert]::ToBase64String($bytes).Replace('+', 'A').Replace('/', 'B').TrimEnd('=')
}

function Test-ProjectMySqlReady {
    param([switch]$InitialRoot)
    $mysql = Join-Path $script:MySqlDirectory 'bin/mysql.exe'
    $previousErrorPreference = $ErrorActionPreference
    try {
        # Native client warnings on stderr must not turn a successful query into failure.
        $ErrorActionPreference = 'Continue'
        if ($InitialRoot) {
            & $mysql --no-defaults --protocol=TCP --host=127.0.0.1 --port=3307 --user=root --skip-password --connect-timeout=1 --execute='SELECT 1' 2>$null | Out-Null
        } else {
            $clientConfig = Join-Path $script:ProjectRoot '.local/mysql/client-root.ini'
            & $mysql "--defaults-extra-file=$clientConfig" --connect-timeout=1 --execute='SELECT 1' 2>$null | Out-Null
        }
        return $LASTEXITCODE -eq 0
    } catch { return $false }
    finally { $ErrorActionPreference = $previousErrorPreference }
}

function Wait-ProjectMySqlReady {
    param($ServerProcess, [switch]$InitialRoot)
    $deadline = [DateTime]::UtcNow.AddSeconds(20)
    while ([DateTime]::UtcNow -lt $deadline) {
        if ($null -ne $ServerProcess -and $ServerProcess.HasExited) {
            throw 'Project MySQL exited; inspect .local/mysql/mysql-error.log'
        }
        if (Test-ProjectMySqlReady -InitialRoot:$InitialRoot) { return }
        Start-Sleep -Milliseconds 250
    }
    throw 'Project MySQL did not accept SELECT 1 within 20 seconds; inspect .local/mysql/mysql-error.log and local client configuration'
}

function Test-LocalPort {
    param([int]$Port)
    $client = New-Object Net.Sockets.TcpClient
    try {
        $connection = $client.ConnectAsync('127.0.0.1', $Port)
        if (-not $connection.Wait(500)) { return $false }
        return $client.Connected
    } catch { return $false } finally { $client.Dispose() }
}
