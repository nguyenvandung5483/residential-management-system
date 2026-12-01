param([switch]$SkipDownloads)
. "$PSScriptRoot/common.ps1"
$ProgressPreference = 'SilentlyContinue'
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
Add-Type -AssemblyName System.IO.Compression.FileSystem

$downloads = Join-Path $ProjectRoot '.cache/downloads'
$tools = Join-Path $ProjectRoot '.tools'
$local = Join-Path $ProjectRoot '.local/mysql'
New-Item -ItemType Directory -Path $downloads, $tools, $local -Force | Out-Null

if (-not $SkipDownloads) {
    if (-not (Test-Path -LiteralPath (Join-Path $NodeDirectory 'node.exe'))) {
        $nodeArchive = Join-Path $downloads 'node.zip'
        Invoke-WebRequest 'https://nodejs.org/dist/v22.23.5/node-v22.23.5-win-x64.zip' -OutFile $nodeArchive -UseBasicParsing
        $checksums = (Invoke-WebRequest 'https://nodejs.org/dist/v22.23.5/SHASUMS256.txt' -UseBasicParsing).Content
        $expected = (($checksums -split "`n" | Where-Object { $_ -match ' node-v22.23.5-win-x64.zip\s*$' }) -split '\s+')[0]
        if (-not $expected -or (Get-FileHash $nodeArchive -Algorithm SHA256).Hash -ne $expected) { throw 'Node SHA-256 validation failed' }
        [IO.Compression.ZipFile]::ExtractToDirectory($nodeArchive, $tools)
    }
    if (-not (Test-Path -LiteralPath (Join-Path $MySqlDirectory 'bin/mysqld.exe'))) {
        $mysqlArchive = Join-Path $downloads 'mysql.zip'
        Invoke-WebRequest 'https://cdn.mysql.com/Downloads/MySQL-8.4/mysql-8.4.13-winx64.zip' -OutFile $mysqlArchive -UseBasicParsing
        [IO.Compression.ZipFile]::ExtractToDirectory($mysqlArchive, $tools)
    }
}
if (-not (Test-Path -LiteralPath (Join-Path $NodeDirectory 'node.exe'))) { throw 'Node portable is missing' }
if (-not (Test-Path -LiteralPath (Join-Path $MySqlDirectory 'bin/mysqld.exe'))) { throw 'MySQL portable is missing' }

$environmentFile = Join-Path $ProjectRoot 'backend/.env.local'
$rootConfig = Join-Path $local 'client-root.ini'
$dataDirectory = Join-Path $local 'data'
$serverConfig = Join-Path $local 'my.ini'

if (-not (Test-Path -LiteralPath $environmentFile)) {
    $databasePassword = New-LocalPassword
    $adminPassword = New-LocalPassword
    $staffPassword = New-LocalPassword
    @"
SPRING_PROFILES_ACTIVE=dev
SERVER_PORT=8080
DB_URL=jdbc:mysql://127.0.0.1:3307/bluemoon?useSSL=false&allowPublicKeyRetrieval=true&connectionTimeZone=UTC
DB_USERNAME=bluemoon_app
DB_PASSWORD=$databasePassword
SESSION_COOKIE_SECURE=false
DEV_SEED_ENABLED=true
BOOTSTRAP_ADMIN_USERNAME=admin
BOOTSTRAP_ADMIN_PASSWORD=$adminPassword
BOOTSTRAP_STAFF_USERNAME=staff
BOOTSTRAP_STAFF_PASSWORD=$staffPassword
TEST_DB_URL=jdbc:mysql://127.0.0.1:3307/bluemoon_test?useSSL=false&allowPublicKeyRetrieval=true&connectionTimeZone=UTC
TEST_DB_USERNAME=bluemoon_app
TEST_DB_PASSWORD=$databasePassword
"@ | Set-Content -LiteralPath $environmentFile -Encoding UTF8
}
Import-LocalEnvironment
if ($env:DB_USERNAME -ne 'bluemoon_app' -or $env:DB_URL -notmatch '^jdbc:mysql://127\.0\.0\.1:3307/bluemoon\?') {
    throw 'Existing backend/.env.local uses another database. Setup will not overwrite it.'
}
if ($env:DB_PASSWORD -notmatch '^[A-Za-z0-9]{16,}$') { throw 'Local setup expects an alphanumeric DB_PASSWORD with at least 16 characters' }
if ($env:TEST_DB_URL -notmatch '^jdbc:mysql://127\.0\.0\.1:3307/([A-Za-z0-9_]+_test)(?:\?.*)?$') {
    throw 'Local setup requires TEST_DB_URL to use a separate schema ending in _test on 127.0.0.1:3307'
}
$testSchema = $Matches[1]
if ($env:TEST_DB_USERNAME -ne $env:DB_USERNAME -or $env:TEST_DB_PASSWORD -ne $env:DB_PASSWORD) {
    throw 'Portable setup uses the same local application account for two separate schemas; configure matching DB and TEST_DB credentials or prepare your test account manually'
}

if (-not (Test-Path -LiteralPath $rootConfig)) {
    if (Test-Path -LiteralPath (Join-Path $dataDirectory 'mysql')) { throw 'Existing MySQL data has no root client configuration. Restore its credentials; setup will not reset data.' }
    $rootPassword = New-LocalPassword
    @"
[client]
host=127.0.0.1
port=3307
user=root
password=$rootPassword
protocol=TCP
"@ | Set-Content -LiteralPath $rootConfig -Encoding ASCII
}
$rootPassword = ((Get-Content -LiteralPath $rootConfig | Where-Object { $_ -match '^password=' }) -replace '^password=', '')
$basePath = $MySqlDirectory.Replace('\', '/')
$dataPath = $dataDirectory.Replace('\', '/')
$logPath = (Join-Path $local 'mysql-error.log').Replace('\', '/')
$pidPath = (Join-Path $local 'mysql.pid').Replace('\', '/')
@"
[mysqld]
basedir="$basePath"
datadir="$dataPath"
port=3307
bind-address=127.0.0.1
mysqlx=OFF
performance_schema=OFF
innodb_buffer_pool_size=64M
max_connections=30
table_open_cache=256
character-set-server=utf8mb4
collation-server=utf8mb4_unicode_ci
log-error="$logPath"
pid-file="$pidPath"
"@ | Set-Content -LiteralPath $serverConfig -Encoding ASCII

$mysql = Join-Path $MySqlDirectory 'bin/mysql.exe'
$mysqld = Join-Path $MySqlDirectory 'bin/mysqld.exe'
$firstStart = -not (Test-Path -LiteralPath (Join-Path $dataDirectory 'mysql'))
if ($firstStart) {
    if (Test-LocalPort 3307) { throw 'Port 3307 is already occupied. No existing server will be modified.' }
    & $mysqld "--defaults-file=$serverConfig" --initialize-insecure
    if ($LASTEXITCODE -ne 0) { throw "MySQL initialization failed; inspect $logPath" }
    $process = Start-Process -FilePath $mysqld -ArgumentList "--defaults-file=`"$serverConfig`"" -WindowStyle Hidden -PassThru
    Wait-ProjectMySqlReady -ServerProcess $process -InitialRoot
    "ALTER USER 'root'@'localhost' IDENTIFIED BY '$rootPassword';" | & $mysql --no-defaults --protocol=TCP --host=127.0.0.1 --port=3307 --user=root
    if ($LASTEXITCODE -ne 0) { throw 'Could not configure the new local root account' }
} else {
    & "$PSScriptRoot/start-mysql.ps1"
}

$sql = @"
CREATE DATABASE IF NOT EXISTS bluemoon CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS $testSchema CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'bluemoon_app'@'localhost' IDENTIFIED BY '$env:DB_PASSWORD';
CREATE USER IF NOT EXISTS 'bluemoon_app'@'127.0.0.1' IDENTIFIED BY '$env:DB_PASSWORD';
GRANT ALL PRIVILEGES ON bluemoon.* TO 'bluemoon_app'@'localhost';
GRANT ALL PRIVILEGES ON $testSchema.* TO 'bluemoon_app'@'localhost';
GRANT ALL PRIVILEGES ON bluemoon.* TO 'bluemoon_app'@'127.0.0.1';
GRANT ALL PRIVILEGES ON $testSchema.* TO 'bluemoon_app'@'127.0.0.1';
"@
$sql | & $mysql "--defaults-extra-file=$rootConfig"
if ($LASTEXITCODE -ne 0) { throw 'Could not prepare application databases' }
$frontendEnvironment = Join-Path $ProjectRoot 'frontend/.env.local'
if (-not (Test-Path -LiteralPath $frontendEnvironment)) {
    Copy-Item -LiteralPath (Join-Path $ProjectRoot 'frontend/.env.example') -Destination $frontendEnvironment
}
Write-Output "Local MySQL is ready at 127.0.0.1:3307. Databases: bluemoon, $testSchema."
Write-Output 'Generated credentials are in ignored backend/.env.local; they have not been printed.'
