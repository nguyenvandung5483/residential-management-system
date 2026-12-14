param([string]$BaseUrl = 'http://127.0.0.1:8080/api', [string]$ResumeTag)
$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [Text.Encoding]::UTF8
. "$PSScriptRoot/common.ps1"
Initialize-ProjectTools
Import-LocalEnvironment
if ($env:DB_URL -notmatch '127\.0\.0\.1:3307/bluemoon(\?|$)') { throw 'Only the local bluemoon database is supported.' }
$mysqlExe = Join-Path $MySqlDirectory 'bin/mysql.exe'
$config = Join-Path $ProjectRoot '.local/mysql/client-root.ini'
$backup = Join-Path $ProjectRoot ('.local/mysql/backups/before-demo-' + (Get-Date -Format yyyyMMdd-HHmmss) + '.sql')
New-Item -ItemType Directory -Force -Path (Split-Path $backup) | Out-Null
& (Join-Path $MySqlDirectory 'bin/mysqldump.exe') "--defaults-extra-file=$config" --single-transaction --set-gtid-purged=OFF "--result-file=$backup" bluemoon
if ($LASTEXITCODE -ne 0) { throw 'Backup failed' }
    function New-Session { return New-Object Microsoft.PowerShell.Commands.WebRequestSession }

    function Invoke-Api {
        param(
            [string]$Method,
            [string]$Path,
            [object]$Body = $null,
            [Microsoft.PowerShell.Commands.WebRequestSession]$Session
        )
        $headers = @{}
        if ($Method -in @('POST', 'PUT', 'PATCH', 'DELETE')) {
            $csrf = Invoke-RestMethod -Uri "$baseUrl/auth/csrf" -Method Get -WebSession $Session
            $headers[$csrf.headerName] = $csrf.token
        }
        $params = @{
            Uri         = "$baseUrl$Path"
            Method      = $Method
            WebSession  = $Session
            Headers     = $headers
            TimeoutSec  = 70
            ContentType = 'application/json; charset=utf-8'
        }
        if ($null -ne $Body) {
            $json = $Body | ConvertTo-Json -Depth 10 -Compress
            $params.Body = [System.Text.Encoding]::UTF8.GetBytes($json)
        }
        try {
            return Invoke-RestMethod @params
        } catch {
            $respBody = ''
            if ($_.Exception.Response) {
                $reader = New-Object System.IO.StreamReader($_.Exception.Response.GetResponseStream())
                $respBody = $reader.ReadToEnd()
            }
            throw "API failed: $Method $Path -> $($_.Exception.Message)`nResponse: $respBody"
        }
    }


$adminSession = New-Session
$null = Invoke-Api POST '/auth/login' @{ username=$env:BOOTSTRAP_ADMIN_USERNAME; password=$env:BOOTSTRAP_ADMIN_PASSWORD } $adminSession
function Api($method, $path, $body=$null) { Invoke-Api -Method $method -Path $path -Body $body -Session $adminSession }
$today = [TimeZoneInfo]::ConvertTimeBySystemTimeZoneId([DateTime]::UtcNow, 'SE Asia Standard Time').Date
$tag = 'BM' + (Get-Date -Format 'yyyyMMddHHmmss')
$names = @('Nguyễn Minh Tuấn','Trần Quốc Bảo','Lê Hoàng Nam','Phạm Ngọc Anh','Vũ Đức Thành','Đỗ Minh Châu','Hoàng Văn Hải','Bùi Thu Hương')
$wives = @('Lê Thu Hà','Phạm Ngọc Lan','Đỗ Thị Mai','Vũ Minh Anh','Nguyễn Thị Hạnh','Trần Anh Tú','Lê Bảo Ngọc','Phạm Đức Huy')
$homes = @()
$codes = @()
if ($ResumeTag) {
    $tag = $ResumeTag
    $homes = @((Api GET '/households?size=100').items | Where-Object { $_.account.username -like "cudan_$($tag.ToLower())_*" } | Sort-Object { [int]($_.account.username.Split('_')[-1]) })
    $codes = @($homes | ForEach-Object { $_.apartment.code })
} else {
$usedCodes = @(& $mysqlExe "--defaults-extra-file=$config" -N -B -D bluemoon -e 'SELECT code FROM apartments;')
if ($LASTEXITCODE -ne 0) { throw 'Could not load existing apartment codes.' }
$roomIndex = 0
for ($i=0; $i -lt 10; $i++) {
    do {
        $floor = [int][Math]::Floor($roomIndex / 10) + 1
        if ($floor -gt 30) { throw 'No available demo apartment numbers on floors 1 to 30.' }
        $code = '{0}{1:D2}' -f $floor, ($roomIndex % 10 + 1)
        $roomIndex++
    } while ($code -in $usedCodes)
    $a = Api POST '/apartments' @{code=$code;floor=$floor;area=(65+$i*5)}
    $usedCodes += $code
    if ($i -ge 8) { continue }
    $h = Api POST '/household-intake' @{
        apartmentId=$a.id;moveInDate=$today.AddMonths(-6).ToString('yyyy-MM-dd');note='Hộ gia đình cư trú tại BlueMoon'
        account=@{username="cudan_$($tag.ToLower())_$($i+1)";password='CuDan@2026';email="cudan.$tag.$i@example.com"}
        representative=@{fullName=$names[$i];birthDate='1985-05-18';gender='MALE';phone=('09012345{0:D2}' -f $i);identityNumber=('9'+(Get-Date -Format 'MMddHHmm')+('{0:D3}' -f ($i*3)))}
        members=@(
            @{fullName=$wives[$i];birthDate='1988-09-22';gender='FEMALE';relationship='Vợ';identityNumber=('9'+(Get-Date -Format 'MMddHHmm')+('{0:D3}' -f ($i*3+1)))},
            @{fullName=(@('Nguyễn','Trần','Lê','Phạm','Vũ','Đỗ','Hoàng','Bùi')[$i]+' Bảo An');birthDate='2015-04-08';gender='FEMALE';relationship='Con';identityNumber=('9'+(Get-Date -Format 'MMddHHmm')+('{0:D3}' -f ($i*3+2)))}
        )
    }
    $homes += $h; $codes += $code
    $v = Api POST '/vehicles' @{householdId=$h.id;licensePlate=('29B'+(Get-Date -Format 'HHmmss')+('{0:D2}' -f $i));vehicleType='MOTORBIKE';startDate=$today.AddDays(-60).ToString('yyyy-MM-dd')}
    if ($i%2 -eq 0) { $null = Api POST '/vehicles' @{householdId=$h.id;licensePlate=('30A'+(Get-Date -Format 'HHmmss')+('{0:D2}' -f $i));vehicleType='CAR';startDate=$today.AddDays(-40).ToString('yyyy-MM-dd')} }
    if ($i -eq 7) { $null = Api POST "/vehicles/$($v.id)/stop" @{endDate=$today.ToString('yyyy-MM-dd')} }
    Write-Host "Created household $($i+1)/8"
}
}
$types = (Api GET '/fee-types?size=100').items
if (-not $types) { $types = Api GET '/fee-types' }
$service = $types | Where-Object code -eq 'SERVICE' | Select-Object -First 1
$management = $types | Where-Object code -eq 'MANAGEMENT' | Select-Object -First 1
$usedPeriods = @((Api GET '/fee-periods?size=100').items)
$billingDate = $today
while (@($usedPeriods | Where-Object { $_.year -eq $billingDate.Year -and $_.month -eq $billingDate.Month -and $_.periodType -eq 'MONTHLY_GENERAL' -and $_.name -notlike ('* - tháng {0:MM/yyyy}' -f $billingDate) }).Count -gt 0) { $billingDate = $billingDate.AddMonths(-1) }
$periodIds = @()
foreach ($n in 1..3) {
    $kind = @('MONTHLY_GENERAL','UTILITY','SPECIAL')[$n-1]
    $titles = @('Phí dịch vụ và gửi xe','Tiền điện nước','Quỹ bảo trì thang máy')
    $periodSuffix = ' - tháng {0:MM/yyyy}' -f $billingDate
    $pbody = @{year=$billingDate.Year;month=$billingDate.Month;name=($titles[$n-1]+$periodSuffix);description='Thu các khoản phí chung cư';dueDate=$today.AddDays(10).ToString('yyyy-MM-dd');expectedEndDate=$today.AddDays(20).ToString('yyyy-MM-dd');periodType=$kind}
    if ($kind -eq 'SPECIAL') { $pbody.adhocAmount=150000 }
    if ($kind -eq 'MONTHLY_GENERAL') { $pbody.items=@(@{feeTypeId=$service.id;unitPrice=7000},@{feeTypeId=$management.id;unitPrice=5000}) }
    $p = $usedPeriods | Where-Object { $_.name -eq $pbody.name -and $_.periodType -eq $kind } | Select-Object -First 1
    if (-not $p) { $p = Api POST '/fee-periods' $pbody }
    $periodIds += $p.id
    if ($kind -eq 'UTILITY') {
        $rows = @()
        for ($i=0;$i -lt $homes.Count;$i++) { $rows += @{apartmentCode=$codes[$i];electricityPrevious=1000;electricityCurrent=(1180+25*$i);waterPrevious=100;waterCurrent=(112+$i);electricityMeterReset=$false;waterMeterReset=$false;note='Chỉ số điện nước tháng này'} }
        $null = Api POST "/fee-periods/$($p.id)/utility-readings/confirm" @{rows=$rows}
    }
    if (-not $p.collectionStartedAt) { $null = Api POST "/fee-periods/$($p.id)/start" @{} }
    $invoices = (Api GET "/invoices?feePeriodId=$($p.id)&size=100").items
    $sampleInvoices = @($invoices | Where-Object { $_.apartmentCodeSnapshot -in $codes -and $_.status -eq 'UNPAID' })
    foreach ($inv in ($sampleInvoices | Where-Object { $_.apartmentCodeSnapshot -in @($codes | Select-Object -First 4) })) { $null = Api POST "/invoices/$($inv.id)/cash-payment" @{requestId="$tag-CASH-$($inv.id)";confirmed=$true} }
    Write-Host "Created $kind period $($p.id)"
}
foreach ($n in 1..2) {
    $c = Api POST '/donation-campaigns' @{code="$tag-Q$n";name=(@('Quỹ khuyến học','Ủng hộ đồng bào vùng lũ')[$n-1]+(' - năm {0}' -f $today.Year));purpose='Đóng góp tự nguyện của cộng đồng cư dân';startsOn=$today.AddDays(-5).ToString('yyyy-MM-dd');endsOn=$today.AddDays(30).ToString('yyyy-MM-dd')}
    foreach ($h in ($homes | Select-Object -First 4)) { $null = Api POST "/donation-campaigns/$($c.id)/donations" @{householdId=$h.id;amount=(100000*$n);paymentMethod='CASH';note='Đóng góp tự nguyện'} }
    if ($n -eq 2) { $null = Api POST "/donation-campaigns/$($c.id)/close" @{} }
}
for ($i=0;$i -lt 3;$i++) {
    $h = $homes[$i]
    $detail = Api GET "/households/$($h.id)"
    $member = $detail.members | Where-Object { -not $_.representative } | Select-Object -First 1
    $null = Api POST '/residence-registrations' @{householdId=$h.id;residentId=$member.id;registrationType='TEMPORARY_ABSENCE';startDate=$today.ToString('yyyy-MM-dd');endDate=$today.AddDays(14).ToString('yyyy-MM-dd');addressOrDestination='Đà Nẵng';reason='Đi công tác'}
    $residentSession = New-Session
    $null = Invoke-Api POST '/auth/login' @{username=$h.account.username;password='CuDan@2026'} $residentSession
    $null = Invoke-Api POST '/residence-requests/add-member' @{reason='Bổ sung thành viên gia đình';startDate=$today.ToString('yyyy-MM-dd');phone='0909876543';data=@{fullName='Nguyễn Minh Khang';birthDate='2000-03-10';gender='MALE';relationship='Em';identityNumber=('8'+(Get-Date -Format 'MMddHHmm')+('{0:D3}' -f $i))}} $residentSession
}
$demoPeriods = @((Api GET '/fee-periods?size=100').items | Where-Object { $_.id -in $periodIds })
$unpaid = @()
foreach ($dp in $demoPeriods) { $unpaid += @((Api GET "/invoices?feePeriodId=$($dp.id)&size=100").items | Where-Object { $_.apartmentCodeSnapshot -in $codes -and $_.status -eq 'UNPAID' }) }
if ($unpaid.Count -gt 0) {
    $qr = Api POST "/invoices/$($unpaid[0].id)/qr-payment" @{requestId="$tag-QR-1"}
    Write-Host "Created pending QR transaction $($qr.transactionId)"
}
if ($unpaid.Count -gt 1) { $null = Api POST "/invoices/$($unpaid[1].id)/qr-payment" @{requestId="$tag-QR-2"} }
Write-Host 'Added residence requests, temporary absence and QR payment examples.'
Write-Host "Backup: $backup"
Write-Host "Resident usernames: cudan_$($tag.ToLower())_1 through _8. Password: CuDan@2026"
