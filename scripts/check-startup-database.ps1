# Read-only preflight; called after common.ps1 and Import-LocalEnvironment.
$connection = [Uri]($env:DB_URL -replace '^jdbc:', '')
if ($connection.Scheme -ne 'mysql' -or $connection.AbsolutePath -notmatch '^/[A-Za-z0-9_]+$') {
    throw 'DB_URL must specify a MySQL database explicitly.'
}
$schema = $connection.AbsolutePath.Substring(1)
$mysqlClient = Join-Path $MySqlDirectory 'bin/mysql.exe'
if (-not (Test-Path -LiteralPath $mysqlClient)) { throw 'MySQL client is missing. Run scripts/setup-local.ps1 first.' }
$clientArguments = @('--no-defaults', '--protocol=TCP', ('--host=' + $connection.Host),
    ('--port=' + $(if ($connection.Port -gt 0) { $connection.Port } else { 3306 })),
    ('--user=' + $env:DB_USERNAME), '--connect-timeout=5', '--batch', '--skip-column-names')
$previousPassword = $env:MYSQL_PWD
try {
    # Do not put credentials in arguments, logs or console output.
    $env:MYSQL_PWD = $env:DB_PASSWORD
    $sql = "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='$schema' AND table_name='flyway_schema_history'"
    $exists = & $mysqlClient @clientArguments "--execute=$sql"
    if ($LASTEXITCODE -ne 0) { throw 'Cannot connect to the configured application database. Check backend/.env.local.' }
    if ([int]$exists -ne 1) { throw 'Database has no Flyway history. Inspect it manually; the launcher will not baseline or repair it.' }
    $history = & $mysqlClient @clientArguments "--database=$schema" '--execute=SELECT COALESCE(MAX(CAST(version AS UNSIGNED)),0),SUM(success=0) FROM flyway_schema_history'
    if ($LASTEXITCODE -ne 0) { throw 'Cannot read Flyway history.' }
    $fields = ($history -join '').Split("`t")
    if ([int]$fields[1] -ne 0) { throw 'Database contains a failed migration. The launcher will not repair it.' }
    $current = [int]$fields[0]
    $latest = (Get-ChildItem -LiteralPath (Join-Path $ProjectRoot 'backend/src/main/resources/db/migration') -Filter 'V*.sql' |
        ForEach-Object { if ($_.Name -match '^V(\d+)__') { [int]$Matches[1] } } | Measure-Object -Maximum).Maximum
    if ($current -gt $latest) { throw "Database V$current is newer than this code (V$latest). Use the matching branch." }
    [pscustomobject]@{ Current=$current; Latest=[int]$latest; Schema=$schema; ClientArguments=$clientArguments }
} finally { $env:MYSQL_PWD = $previousPassword }
