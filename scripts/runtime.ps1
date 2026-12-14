# Shared ownership checks for the fixed local BlueMoon instance.
$script:BlueMoonRuntimeFile = Join-Path $ProjectRoot '.local/bluemoon-runtime.json'
function Get-BlueMoonFingerprint {
    $files = @(Get-ChildItem -LiteralPath (Join-Path $ProjectRoot 'backend/src/main') -Recurse -File)
    foreach ($relative in @('backend/pom.xml','scripts/backend.ps1','scripts/start-all.ps1','scripts/runtime.ps1')) {
        $files += Get-Item -LiteralPath (Join-Path $ProjectRoot $relative)
    }
    $parts = foreach ($file in ($files | Sort-Object FullName)) {
        $file.FullName + ':' + (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash
    }
    $environmentPath = Join-Path $ProjectRoot 'backend/.env.local'
    if (Test-Path -LiteralPath $environmentPath) { $parts += (Get-Item -LiteralPath $environmentPath).LastWriteTimeUtc.Ticks.ToString() }
    $hash = [Security.Cryptography.SHA256]::Create()
    try { return [BitConverter]::ToString($hash.ComputeHash([Text.Encoding]::UTF8.GetBytes(($parts -join "`n")))).Replace('-', '') }
    finally { $hash.Dispose() }
}
function Get-BlueMoonProcessRecord($Process) {
    # Start-Process can return before Windows has populated the executable path.
    for ($attempt = 0; $attempt -lt 40; $attempt++) {
        $running = Get-Process -Id $Process.Id -ErrorAction SilentlyContinue
        if ($null -eq $running) { throw 'BlueMoon process exited before its ownership could be recorded.' }
        if ($running.Path) {
            return @{ id=$running.Id; startedAtTicks=$running.StartTime.ToUniversalTime().Ticks.ToString(); executable=$running.Path }
        }
        Start-Sleep -Milliseconds 50
    }
    throw 'Cannot verify the executable path of the new BlueMoon process.'
}
function Test-BlueMoonProcess($Record) {
    if ($null -eq $Record) { return $false }
    $process = Get-Process -Id ([int]$Record.id) -ErrorAction SilentlyContinue
    if ($null -eq $process) { return $false }
    return $process.Path -eq $Record.executable -and $process.StartTime.ToUniversalTime().Ticks.ToString() -eq $Record.startedAtTicks
}
function Read-BlueMoonRuntime {
    if (-not (Test-Path -LiteralPath $script:BlueMoonRuntimeFile)) { return $null }
    try { $state = Get-Content -LiteralPath $script:BlueMoonRuntimeFile -Raw | ConvertFrom-Json }
    catch { throw "Cannot read $script:BlueMoonRuntimeFile. Inspect the local runtime record." }
    if ($state.projectRoot -ne $ProjectRoot) { throw 'Runtime record belongs to a different BlueMoon folder.' }
    return $state
}
function Write-BlueMoonRuntime($State) {
    [IO.File]::WriteAllText($script:BlueMoonRuntimeFile, ($State | ConvertTo-Json -Depth 5), (New-Object Text.UTF8Encoding($false)))
}
function Stop-BlueMoonRuntime($State) {
    foreach ($record in @($State.frontend, $State.backend)) {
        if (Test-BlueMoonProcess $record) {
            $previousPreference = $ErrorActionPreference
            try {
                $ErrorActionPreference = 'Continue'
                & taskkill.exe /PID ([int]$record.id) /T /F 2>$null | Out-Null
                if ($LASTEXITCODE -notin @(0,128)) { throw "Could not stop the recorded BlueMoon process $($record.id)." }
            } finally { $ErrorActionPreference = $previousPreference }
        }
    }
    if (Test-Path -LiteralPath $script:BlueMoonRuntimeFile) { Remove-Item -LiteralPath $script:BlueMoonRuntimeFile }
}
function Test-BlueMoonHealth([string]$Url) {
    try {
        $health = Invoke-RestMethod -Uri $Url -TimeoutSec 2
        return $health.status -eq 'UP' -and $health.application -eq 'BlueMoon API'
    } catch { return $false }
}
