param([ValidateSet(8080, 5173)][int]$Port = 8080)
. "$PSScriptRoot/common.ps1"
Import-LocalEnvironment
$base = "http://127.0.0.1:$Port/api/auth"

function Assert-AuthStatus {
    param([scriptblock]$Request, [int]$Expected)
    try { $null = & $Request; throw "Expected HTTP $Expected but request succeeded" }
    catch {
        if (-not $_.Exception.Response -or [int]$_.Exception.Response.StatusCode -ne $Expected) { throw }
        Write-Output "PASS: expected HTTP $Expected"
    }
}

foreach ($role in @('ADMIN', 'STAFF')) {
    $session = New-Object Microsoft.PowerShell.Commands.WebRequestSession
    Assert-AuthStatus { Invoke-RestMethod "$base/me" -WebSession $session } 401
    $token = Invoke-RestMethod "$base/csrf" -WebSession $session
    $oldId = $session.Cookies.GetCookies([Uri]$base)['JSESSIONID'].Value
    $headers = @{}
    $headers[$token.headerName] = $token.token
    $username = [Environment]::GetEnvironmentVariable("BOOTSTRAP_${role}_USERNAME", 'Process')
    $password = [Environment]::GetEnvironmentVariable("BOOTSTRAP_${role}_PASSWORD", 'Process')
    if (-not $username -or -not $password) { throw "Missing bootstrap credentials for $role" }
    $body = @{ username = $username; password = $password } | ConvertTo-Json -Compress
    Assert-AuthStatus { Invoke-RestMethod "$base/login" -Method Post -WebSession $session -ContentType 'application/json' -Body $body } 403
    $wrong = @{ username = $username; password = 'Intentionally-Wrong-Password' } | ConvertTo-Json -Compress
    Assert-AuthStatus { Invoke-RestMethod "$base/login" -Method Post -WebSession $session -Headers $headers -ContentType 'application/json' -Body $wrong } 401
    $user = Invoke-RestMethod "$base/login" -Method Post -WebSession $session -Headers $headers -ContentType 'application/json' -Body $body
    $newId = $session.Cookies.GetCookies([Uri]$base)['JSESSIONID'].Value
    if ($oldId -eq $newId) { throw 'Session ID was not rotated' }
    $me = Invoke-RestMethod "$base/me" -WebSession $session
    if ($user.role -ne $role -or $me.id -ne $user.id -or $me.username -ne $username) { throw "Unexpected identity for $role" }
    Assert-AuthStatus { Invoke-RestMethod "$base/login" -Method Post -WebSession $session -Headers $headers -ContentType 'application/json' -Body $body } 403
    $fresh = Invoke-RestMethod "$base/csrf" -WebSession $session
    $headers[$fresh.headerName] = $fresh.token
    $null = Invoke-RestMethod "$base/login" -Method Post -WebSession $session -Headers $headers -ContentType 'application/json' -Body $body
    Write-Output "PASS: $role login, session ID rotation, me, CSRF rotation and new token"
    $logoutToken = Invoke-RestMethod "$base/csrf" -WebSession $session
    $headers = @{}
    $headers[$logoutToken.headerName] = $logoutToken.token
    $oldSessionId = $session.Cookies.GetCookies([Uri]$base)['JSESSIONID'].Value
    Assert-AuthStatus { Invoke-RestMethod "$base/logout" -Method Post -WebSession $session } 403
    $logoutResult = Invoke-WebRequest "$base/logout" -Method Post -WebSession $session -Headers $headers -UseBasicParsing
    if ($logoutResult.StatusCode -ne 204 -or $logoutResult.Headers['Set-Cookie'] -notmatch 'JSESSIONID=.*Max-Age=0') { throw 'Logout did not clear session cookie' }
    Assert-AuthStatus { Invoke-RestMethod "$base/me" -WebSession $session } 401
    $replayHeaders = @{ Cookie = "JSESSIONID=$oldSessionId" }
    Assert-AuthStatus { Invoke-RestMethod "$base/me" -Headers $replayHeaders } 401
    Write-Output "PASS: $role logout, deleted cookie and rejected old session replay"
}
Write-Output 'Auth API checks passed. No passwords or tokens printed.'
