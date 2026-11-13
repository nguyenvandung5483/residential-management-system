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

function Test-LocalPort {
    param([int]$Port)
    $client = New-Object Net.Sockets.TcpClient
    try {
        $connection = $client.ConnectAsync('127.0.0.1', $Port)
        if (-not $connection.Wait(500)) { return $false }
        return $client.Connected
    } catch { return $false } finally { $client.Dispose() }
}
