param([string]$BaseUrl = 'http://127.0.0.1:8080/api')
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/common.ps1"
Import-LocalEnvironment
$uri = [Uri]$BaseUrl
if ($uri.Scheme -ne 'http' -or $uri.Host -notin @('127.0.0.1', 'localhost') -or $uri.AbsolutePath.TrimEnd('/') -ne '/api' -or $uri.Query -or $uri.Fragment) {
    throw 'Test accounts may only be created on the local HTTP /api endpoint.'
}
if ($env:SPRING_PROFILES_ACTIVE -ne 'dev') { throw 'This script requires the local dev profile.' }
$BaseUrl = $BaseUrl.TrimEnd('/')
function Api($Method, $Path, $Body, $Session) {
    $headers = @{}
    if ($Method -ne 'GET') {
        $csrf = Invoke-RestMethod "$BaseUrl/auth/csrf" -WebSession $Session -TimeoutSec 30
        $headers[$csrf.headerName] = $csrf.token
    }
    $argsMap = @{ Uri="$BaseUrl$Path"; Method=$Method; WebSession=$Session; Headers=$headers; TimeoutSec=30 }
    if ($null -ne $Body) {
        $argsMap.ContentType = 'application/json; charset=utf-8'
        $argsMap.Body = [Text.Encoding]::UTF8.GetBytes(($Body | ConvertTo-Json -Depth 8 -Compress))
    }
    Invoke-RestMethod @argsMap
}
$adminSession = New-Object Microsoft.PowerShell.Commands.WebRequestSession
$actor = Api POST '/auth/login' @{ username=$env:BOOTSTRAP_ADMIN_USERNAME; password=$env:BOOTSTRAP_ADMIN_PASSWORD } $adminSession
if ($actor.role -ne 'ADMIN') { throw 'Bootstrap credentials must belong to an ADMIN.' }
$accounts = @(
    @{ username='test_admin'; password='Admin@Test2026'; role='ADMIN'; fullName='Test Administrator' },
    @{ username='test_staff'; password='Staff@Test2026'; role='STAFF'; fullName='Test Staff' },
    @{ username='test_resident'; password='Resident@Test2026'; role='RESIDENT'; fullName='Test Resident' }
)
foreach ($account in $accounts) {
    $existing = @((Api GET "/users?q=$($account.username)&size=100" $null $adminSession).items | Where-Object username -eq $account.username)
    if ($existing.Count -gt 0) {
        if ($existing[0].role -ne $account.role -or -not $existing[0].active) {
            throw "Account $($account.username) exists with another role or is disabled; no changes were made to it."
        }
        Write-Host "Keeping existing account: $($account.username)"
        continue
    }
    if ($account.role -ne 'RESIDENT') {
        $null = Api POST '/users' $account $adminSession
    } else {
        # Select a free code rather than taking over an existing household/apartment.
        $apartment = $null
        foreach ($floor in 1..30) {
            foreach ($room in 1..10) {
                $code = '{0}{1:D2}' -f $floor, $room
                $matches = @((Api GET "/apartments?q=$code&size=100" $null $adminSession).items | Where-Object code -eq $code)
                if ($matches.Count -eq 0) {
                    $apartment = Api POST '/apartments' @{code=$code;floor=$floor;area=70} $adminSession
                    break
                }
            }
            if ($null -ne $apartment) { break }
        }
        if ($null -eq $apartment) { throw 'No unused sample apartment code is available.' }
        $identity = '999' + (Get-Random -Minimum 100000000 -Maximum 999999999)
        $null = Api POST '/household-intake' @{
            apartmentId=$apartment.id; moveInDate=(Get-Date -Format 'yyyy-MM-dd'); note='Local test household'
            account=@{username=$account.username;password=$account.password;email='test.resident@example.com'}
            representative=@{fullName=$account.fullName;birthDate='1990-01-01';gender='MALE';identityNumber=$identity}
            members=@()
        } $adminSession
        Write-Host "Test resident apartment: $($apartment.code)"
    }
    Write-Host "Created: $($account.username)"
}
# Verify the documented credentials with independent cookie sessions.
foreach ($account in $accounts) {
    $session = New-Object Microsoft.PowerShell.Commands.WebRequestSession
    try { $loggedIn = Api POST '/auth/login' @{username=$account.username;password=$account.password} $session }
    catch { throw "Cannot log in as $($account.username). An existing password may have changed; this script does not reset it." }
    if ($loggedIn.role -ne $account.role) { throw "Unexpected role for $($account.username)" }
    if ($account.role -eq 'RESIDENT') { $null = Api GET '/households/me' $null $session }
    Write-Host "Login verified: $($account.username) ($($account.role))"
}
