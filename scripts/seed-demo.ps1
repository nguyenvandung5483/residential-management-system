param(
    [switch]$ResetEmptyApartments = $true
)

$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

. "$PSScriptRoot/common.ps1"
Initialize-ProjectTools
Import-LocalEnvironment

if (-not $env:DB_URL -or $env:DB_URL -notmatch '/bluemoon(\?|$)') {
    throw "Refusing to seed: DB_URL must target the local 'bluemoon' database (found '$($env:DB_URL)'). Never target bluemoon_test."
}

$clientConfig = Join-Path $ProjectRoot '.local/mysql/client-root.ini'
$mysqlExe = Join-Path $MySqlDirectory 'bin/mysql.exe'
$mysqldumpExe = Join-Path $MySqlDirectory 'bin/mysqldump.exe'
if (-not (Test-Path -LiteralPath $mysqlExe)) { throw "MySQL client missing at $mysqlExe" }
if (-not (Test-Path -LiteralPath $mysqldumpExe)) { throw "mysqldump missing at $mysqldumpExe" }

$existingHouseholds = [int]((& $mysqlExe "--defaults-extra-file=$clientConfig" -N -B -D bluemoon -e "SELECT COUNT(*) FROM households;").Trim())
if ($existingHouseholds -gt 0) {
    throw "Database 'bluemoon' already contains $existingHouseholds households. Reset or restore first before re-seeding."
}

if ($ResetEmptyApartments) {
    & $mysqlExe "--defaults-extra-file=$clientConfig" -D bluemoon -e "DELETE FROM apartments WHERE id NOT IN (SELECT apartment_id FROM households);"
}

# Start an ephemeral Spring Boot backend on port 18080 with QR_PAYMENT_MODE=mock targeting bluemoon
$jarPath = Join-Path $ProjectRoot 'backend/target/bluemoon-api-0.1.0-SNAPSHOT.jar'
if (-not (Test-Path -LiteralPath $jarPath)) {
    throw "Backend JAR missing at $jarPath. Run scripts/backend.ps1 -Task build first."
}

$seedPort = 18080
$baseUrl = "http://127.0.0.1:$seedPort/api"
$seedStdout = Join-Path $ProjectRoot '.local/seed-backend.log'
$seedStderr = Join-Path $ProjectRoot '.local/seed-backend-err.log'
$env:SERVER_PORT = "$seedPort"
$env:QR_PAYMENT_MODE = 'mock'

Write-Host "Starting temporary backend API on port $seedPort (QR_PAYMENT_MODE=mock)..."
$javaProcess = Start-Process -FilePath 'java' -ArgumentList "-jar", "`"$jarPath`"" -WorkingDirectory (Join-Path $ProjectRoot 'backend') -RedirectStandardOutput $seedStdout -RedirectStandardError $seedStderr -WindowStyle Hidden -PassThru

try {
    $deadline = (Get-Date).AddSeconds(60)
    $ready = $false
    while ((Get-Date) -lt $deadline) {
        if ($javaProcess.HasExited) {
            $errTail = (Get-Content -LiteralPath $seedStderr -Tail 20 -ErrorAction SilentlyContinue) -join "`n"
            throw "Temporary backend exited prematurely ($($javaProcess.ExitCode)):`n$errTail"
        }
        try {
            $health = Invoke-RestMethod -Uri "$baseUrl/health" -Method Get -TimeoutSec 2
            if ($health) { $ready = $true; break }
        } catch {
            Start-Sleep -Milliseconds 700
        }
    }
    if (-not $ready) { throw "Timed out waiting for temporary backend on $baseUrl" }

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

    function Sign-QrCallback {
        param(
            [string]$EventId,
            [string]$ProviderReference,
            [string]$SourceTransactionId,
            [string]$Amount,
            [string]$Currency,
            [string]$Status,
            [string]$Secret = 'bluemoon-mock-only'
        )
        $canonical = "$EventId`n$ProviderReference`n$SourceTransactionId`n$Amount`n$Currency`n$Status"
        $hmac = New-Object System.Security.Cryptography.HMACSHA256
        $hmac.Key = [System.Text.Encoding]::UTF8.GetBytes($Secret)
        $hash = $hmac.ComputeHash([System.Text.Encoding]::UTF8.GetBytes($canonical))
        return ([System.BitConverter]::ToString($hash) -replace '-', '').ToLowerInvariant()
    }

    $adminUser = $env:BOOTSTRAP_ADMIN_USERNAME
    $adminPass = $env:BOOTSTRAP_ADMIN_PASSWORD
    $staff01User = 'staff01'
    $staff01Pass = 'StaffDemo@2026'
    $resA101User = 'resident_a101'
    $resA101Pass = 'CuDanA101@2026'
    $resA102User = 'resident_a102'
    $resA102Pass = 'CuDanA102@2026'
    $resA201User = 'resident_a201'
    $resA201Pass = 'CuDanA201@2026'
    $resA202User = 'resident_a202'
    $resA202Pass = 'CuDanA202@2026'

    $adminSession = New-Session
    $null = Invoke-Api -Method POST -Path '/auth/login' -Session $adminSession -Body @{ username = $adminUser; password = $adminPass }

    # 1. Create STAFF01
    $null = Invoke-Api -Method POST -Path '/users' -Session $adminSession -Body @{
        username = $staff01User
        password = $staff01Pass
        fullName = 'Trần Thị Minh Châu'
        role     = 'STAFF'
    }
    $staffSession = New-Session
    $null = Invoke-Api -Method POST -Path '/auth/login' -Session $staffSession -Body @{ username = $staff01User; password = $staff01Pass }

    # 2. Create 6 Apartments (4 occupied, 2 vacant: B101, B102)
    $aptSpecs = @(
        @{ code = 'A101'; floor = 1; area = 68.50 },
        @{ code = 'A102'; floor = 1; area = 76.00 },
        @{ code = 'A201'; floor = 2; area = 88.50 },
        @{ code = 'A202'; floor = 2; area = 112.00 },
        @{ code = 'B101'; floor = 1; area = 65.50 },
        @{ code = 'B102'; floor = 1; area = 94.00 }
    )
    $aptIds = @{}
    foreach ($spec in $aptSpecs) {
        $created = Invoke-Api -Method POST -Path '/apartments' -Session $adminSession -Body $spec
        $aptIds[$spec.code] = [long]$created.id
    }

    $vnTz = [System.TimeZoneInfo]::FindSystemTimeZoneById('SE Asia Standard Time')
    $today = [System.TimeZoneInfo]::ConvertTimeFromUtc([DateTime]::UtcNow, $vnTz).Date
    $todayStr = $today.ToString('yyyy-MM-dd')

    # 3a. Prior household at A101 -> move-out (historical isolation demo)
    $oldMoveIn = $today.AddDays(-140).ToString('yyyy-MM-dd')
    $oldMoveOut = $today.AddDays(-45).ToString('yyyy-MM-dd')
    $oldHousehold = Invoke-Api -Method POST -Path '/household-intake' -Session $staffSession -Body @{
        apartmentId    = $aptIds['A101']
        moveInDate     = $oldMoveIn
        note           = 'Hộ cư trú giai đoạn trước tại A101'
        account        = @{ username = 'old_a101'; password = 'OldResident@2026'; email = 'old.a101@bluemoon.vn' }
        representative = @{ fullName = 'Nguyễn Văn Hùng'; birthDate = '1979-03-12'; gender = 'MALE'; phone = '0901000111'; identityNumber = '001079000101'; note = 'Chủ hộ cũ A101' }
        members        = @()
    }
    $null = Invoke-Api -Method POST -Path "/households/$($oldHousehold.id)/move-out" -Session $staffSession -Body @{
        moveOutDate = $oldMoveOut
        reason      = 'Chuyển công tác sang thành phố khác'
    }

    # 3b. 4 Current active households
    $hA101 = Invoke-Api -Method POST -Path '/household-intake' -Session $staffSession -Body @{
        apartmentId    = $aptIds['A101']
        moveInDate     = $today.AddDays(-40).ToString('yyyy-MM-dd')
        note           = 'Hộ gia đình trẻ tầng 1'
        account        = @{ username = $resA101User; password = $resA101Pass; email = 'tuan.a101@bluemoon.vn' }
        representative = @{ fullName = 'Nguyễn Minh Tuấn'; birthDate = '1988-05-18'; gender = 'MALE'; phone = '0912345101'; identityNumber = '001088001101' }
        members        = @(
            @{ fullName = 'Lê Thị Thu Hà'; birthDate = '1990-09-22'; gender = 'FEMALE'; relationship = 'Vợ'; identityNumber = '001190001102'; phone = '0912345102' },
            @{ fullName = 'Nguyễn Bảo An'; birthDate = '2016-04-08'; gender = 'FEMALE'; relationship = 'Con'; identityNumber = '001216001103' }
        )
    }

    $hA102 = Invoke-Api -Method POST -Path '/household-intake' -Session $staffSession -Body @{
        apartmentId    = $aptIds['A102']
        moveInDate     = $today.AddDays(-65).ToString('yyyy-MM-dd')
        account        = @{ username = $resA102User; password = $resA102Pass; email = 'bao.a102@bluemoon.vn' }
        representative = @{ fullName = 'Trần Quốc Bảo'; birthDate = '1984-11-02'; gender = 'MALE'; phone = '0912345201'; identityNumber = '001084002201' }
        members        = @(
            @{ fullName = 'Phạm Ngọc Lan'; birthDate = '1987-07-15'; gender = 'FEMALE'; relationship = 'Vợ'; identityNumber = '001187002202'; phone = '0912345202' },
            @{ fullName = 'Trần Gia Huy'; birthDate = '2014-01-25'; gender = 'MALE'; relationship = 'Con'; identityNumber = '001214002203' }
        )
    }

    $hA201 = Invoke-Api -Method POST -Path '/household-intake' -Session $staffSession -Body @{
        apartmentId    = $aptIds['A201']
        moveInDate     = $today.AddDays(-80).ToString('yyyy-MM-dd')
        account        = @{ username = $resA201User; password = $resA201Pass; email = 'nam.a201@bluemoon.vn' }
        representative = @{ fullName = 'Lê Hoàng Nam'; birthDate = '1981-02-20'; gender = 'MALE'; phone = '0912345301'; identityNumber = '001081003301' }
        members        = @(
            @{ fullName = 'Đỗ Thị Mai'; birthDate = '1983-06-11'; gender = 'FEMALE'; relationship = 'Vợ'; identityNumber = '001183003302'; phone = '0912345302' },
            @{ fullName = 'Lê Thảo Vy'; birthDate = '2007-10-19'; gender = 'FEMALE'; relationship = 'Con'; identityNumber = '001307003303' },
            @{ fullName = 'Lê Minh Khôi'; birthDate = '2012-12-03'; gender = 'MALE'; relationship = 'Con'; identityNumber = '001212003304' }
        )
    }

    $hA202 = Invoke-Api -Method POST -Path '/household-intake' -Session $staffSession -Body @{
        apartmentId    = $aptIds['A202']
        moveInDate     = $today.AddDays(-50).ToString('yyyy-MM-dd')
        account        = @{ username = $resA202User; password = $resA202Pass; email = 'anh.a202@bluemoon.vn' }
        representative = @{ fullName = 'Phạm Thị Ngọc Anh'; birthDate = '1991-08-30'; gender = 'FEMALE'; phone = '0912345401'; identityNumber = '001191004401' }
        members        = @(
            @{ fullName = 'Vũ Đức Thành'; birthDate = '1989-01-14'; gender = 'MALE'; relationship = 'Chồng'; identityNumber = '001089004402'; phone = '0912345402' }
        )
    }

    # 4. Active residence registrations (all 3 types)
    $a101HeadId = [long]($hA101.members | Where-Object { $_.representative } | Select-Object -First 1).id
    $a201ChildId = [long]($hA201.members | Where-Object { -not $_.representative } | Select-Object -Skip 1 -First 1).id
    $a202SpouseId = [long]($hA202.members | Where-Object { -not $_.representative } | Select-Object -First 1).id

    $null = Invoke-Api -Method POST -Path '/residence-registrations' -Session $staffSession -Body @{
        householdId          = [long]$hA101.id
        residentId           = $a101HeadId
        registrationType     = 'PERMANENT_RESIDENCE'
        startDate            = $today.AddDays(-35).ToString('yyyy-MM-dd')
        addressOrDestination = 'Căn hộ A101, Chung cư BlueMoon'
        reason               = 'Đăng ký thường trú chính thức tại chung cư'
    }
    $null = Invoke-Api -Method POST -Path '/residence-registrations' -Session $staffSession -Body @{
        householdId          = [long]$hA201.id
        residentId           = $a201ChildId
        registrationType     = 'TEMPORARY_RESIDENCE'
        startDate            = $today.AddDays(-20).ToString('yyyy-MM-dd')
        endDate              = $today.AddDays(340).ToString('yyyy-MM-dd')
        addressOrDestination = 'Căn hộ A201, Chung cư BlueMoon'
        reason               = 'Đăng ký tạm trú học tập dài hạn'
    }
    $null = Invoke-Api -Method POST -Path '/residence-registrations' -Session $staffSession -Body @{
        householdId          = [long]$hA202.id
        residentId           = $a202SpouseId
        registrationType     = 'TEMPORARY_ABSENCE'
        startDate            = $today.AddDays(-1).ToString('yyyy-MM-dd')
        endDate              = $today.AddDays(14).ToString('yyyy-MM-dd')
        addressOrDestination = 'TP. Đà Nẵng'
        reason               = 'Đi công tác 2 tuần tại chi nhánh miền Trung'
    }

    # 5. Two PENDING residence requests from RESIDENT accounts (A101 add member, A102 update info)
    $a101Session = New-Session
    $null = Invoke-Api -Method POST -Path '/auth/login' -Session $a101Session -Body @{ username = $resA101User; password = $resA101Pass }
    $null = Invoke-Api -Method POST -Path '/residence-requests/add-member' -Session $a101Session -Body @{
        reason    = 'Đón mẹ ruột về sinh sống cùng gia đình'
        startDate = $todayStr
        phone     = '0904567890'
        data      = @{
            fullName       = 'Hoàng Thị Mai Hương'
            birthDate      = '1962-03-10'
            gender         = 'FEMALE'
            relationship   = 'Mẹ'
            identityNumber = '001162009901'
        }
    }

    $a102Session = New-Session
    $null = Invoke-Api -Method POST -Path '/auth/login' -Session $a102Session -Body @{ username = $resA102User; password = $resA102Pass }
    $a102Wife = $hA102.members | Where-Object { -not $_.representative -and $_.gender -eq 'FEMALE' } | Select-Object -First 1
    $null = Invoke-Api -Method POST -Path '/residence-requests' -Session $a102Session -Body @{
        residentId = [long]$a102Wife.id
        reason     = 'Cập nhật lại thông tin quan hệ / họ tên theo giấy tờ mới'
        data       = @{
            fullName       = 'Phạm Ngọc Lan Anh'
            birthDate      = $a102Wife.birthDate
            gender         = $a102Wife.gender
            relationship   = $a102Wife.relationship
            identityNumber = $a102Wife.identityNumber
        }
    }

    # 6. Fee Types
    $serviceType = Invoke-Api -Method POST -Path '/fee-types' -Session $adminSession -Body @{
        code        = 'SERVICE'
        name        = 'Phí dịch vụ chung cư'
        description = 'Chi phí vệ sinh, an ninh, thang máy và tiện ích khu dân cư'
    }
    $mgmtType = Invoke-Api -Method POST -Path '/fee-types' -Session $adminSession -Body @{
        code        = 'MANAGEMENT'
        name        = 'Phí quản lý vận hành'
        description = 'Chi phí quản lý vận hành tòa nhà hàng tháng'
    }

    # Helper to open QR & settle with HMAC signature
    function Settle-InvoiceByQr {
        param([long]$InvoiceId, [string]$RequestSuffix)
        $qr = Invoke-Api -Method POST -Path "/invoices/$InvoiceId/qr-payment" -Session $staffSession -Body @{
            requestId = "DEMO-QR-OPEN-$RequestSuffix"
        }
        $evtId = "DEMO-EVT-$RequestSuffix"
        $srcTx = "SEPAY-DEMO-$RequestSuffix"
        $sig = Sign-QrCallback -EventId $evtId -ProviderReference $qr.providerReference -SourceTransactionId $srcTx -Amount $qr.amount -Currency $qr.currency -Status 'SUCCESS'
        $cbHeaders = @{ 'X-Payment-Signature' = $sig }
        $cbBody = [System.Text.Encoding]::UTF8.GetBytes((@{
            eventId             = $evtId
            providerReference   = $qr.providerReference
            sourceTransactionId = $srcTx
            amount              = [decimal]$qr.amount
            currency            = $qr.currency
            status              = 'SUCCESS'
        } | ConvertTo-Json -Compress))
        $null = Invoke-RestMethod -Uri "$baseUrl/payments/qr/callback" -Method Post -Headers $cbHeaders -ContentType 'application/json; charset=utf-8' -Body $cbBody
    }

    # 7a. Previous month fee period (completed & CLOSED, 2 CASH + 2 QR)
    $prevMonthDate = $today.AddMonths(-1)
    $prevYear = $prevMonthDate.Year
    $prevMonth = $prevMonthDate.Month
    $prevPeriod = Invoke-Api -Method POST -Path '/fee-periods' -Session $adminSession -Body @{
        year            = $prevYear
        month           = $prevMonth
        name            = ("Thu phí chung cư tháng {0:D2}/{1}" -f $prevMonth, $prevYear)
        description     = 'Đợt thu phí định kỳ tháng trước (đã hoàn tất thu 100%)'
        dueDate         = $todayStr
        expectedEndDate = $today.AddDays(5).ToString('yyyy-MM-dd')
    }
    $null = Invoke-Api -Method POST -Path "/fee-periods/$($prevPeriod.id)/items" -Session $staffSession -Body @{ feeTypeId = [long]$serviceType.id; unitPrice = 7000 }
    $null = Invoke-Api -Method POST -Path "/fee-periods/$($prevPeriod.id)/items" -Session $staffSession -Body @{ feeTypeId = [long]$mgmtType.id; unitPrice = 5000 }
    $null = Invoke-Api -Method POST -Path "/fee-periods/$($prevPeriod.id)/start" -Session $staffSession -Body @{}

    $prevInvoices = (Invoke-Api -Method GET -Path "/invoices?feePeriodId=$($prevPeriod.id)&size=20" -Session $staffSession).items
    $idx = 0
    foreach ($inv in $prevInvoices) {
        $idx++
        if ($idx -le 2) {
            $null = Invoke-Api -Method POST -Path "/invoices/$($inv.id)/cash-payment" -Session $staffSession -Body @{
                requestId = "DEMO-PREV-CASH-$idx"
                confirmed = $true
            }
        } else {
            Settle-InvoiceByQr -InvoiceId ([long]$inv.id) -RequestSuffix "PREV-$idx"
        }
    }
    $null = Invoke-Api -Method POST -Path "/fee-periods/$($prevPeriod.id)/close" -Session $adminSession -Body @{}

    # Adjust previous period dates & receipt paid_at to last month in MySQL so monthly statistics/cash-flow show clean separation
    $prevStart = $prevMonthDate.ToString('yyyy-MM-05') + ' 02:00:00'
    $prevDue = $prevMonthDate.ToString('yyyy-MM-20')
    $prevEnd = (New-Object DateTime($prevYear, $prevMonth, [DateTime]::DaysInMonth($prevYear, $prevMonth))).ToString('yyyy-MM-dd')
    $prevClose = $prevMonthDate.ToString('yyyy-MM-28') + ' 10:00:00'
    $prevPaidAt = $prevMonthDate.ToString('yyyy-MM-15') + ' 03:30:00'
    & $mysqlExe "--defaults-extra-file=$clientConfig" -D bluemoon -e @"
UPDATE fee_periods SET due_date='$prevDue', expected_end_date='$prevEnd', collection_started_at='$prevStart', closed_at='$prevClose' WHERE id=$($prevPeriod.id);
UPDATE fee_period_start_results SET collection_started_at='$prevStart' WHERE fee_period_id=$($prevPeriod.id);
UPDATE invoices SET issued_at='$prevStart' WHERE fee_period_id=$($prevPeriod.id);
UPDATE receipts r JOIN invoices i ON i.id = r.invoice_id SET r.paid_at='$prevPaidAt' WHERE i.fee_period_id=$($prevPeriod.id);
"@

    # 7b. Current month fee period (COLLECTING: A201 & A202 paid, A101 & A102 left UNPAID)
    $curYear = $today.Year
    $curMonth = $today.Month
    $curPeriod = Invoke-Api -Method POST -Path '/fee-periods' -Session $adminSession -Body @{
        year            = $curYear
        month           = $curMonth
        name            = ("Thu phí chung cư tháng {0:D2}/{1}" -f $curMonth, $curYear)
        description     = 'Đợt thu phí tháng hiện tại (đang thu)'
        dueDate         = $today.AddDays(10).ToString('yyyy-MM-dd')
        expectedEndDate = $today.AddDays(22).ToString('yyyy-MM-dd')
    }
    $null = Invoke-Api -Method POST -Path "/fee-periods/$($curPeriod.id)/items" -Session $staffSession -Body @{ feeTypeId = [long]$serviceType.id; unitPrice = 7500 }
    $null = Invoke-Api -Method POST -Path "/fee-periods/$($curPeriod.id)/items" -Session $staffSession -Body @{ feeTypeId = [long]$mgmtType.id; unitPrice = 5500 }
    $null = Invoke-Api -Method POST -Path "/fee-periods/$($curPeriod.id)/start" -Session $staffSession -Body @{}

    $curInvoices = (Invoke-Api -Method GET -Path "/invoices?feePeriodId=$($curPeriod.id)&size=20" -Session $staffSession).items
    $invA101 = $curInvoices | Where-Object { $_.apartmentCodeSnapshot -eq 'A101' } | Select-Object -First 1
    $invA201 = $curInvoices | Where-Object { $_.apartmentCodeSnapshot -eq 'A201' } | Select-Object -First 1
    $invA202 = $curInvoices | Where-Object { $_.apartmentCodeSnapshot -eq 'A202' } | Select-Object -First 1

    $null = Invoke-Api -Method POST -Path "/invoices/$($invA201.id)/cash-payment" -Session $staffSession -Body @{
        requestId = 'DEMO-CUR-CASH-A201'
        confirmed = $true
    }
    Settle-InvoiceByQr -InvoiceId ([long]$invA202.id) -RequestSuffix 'CUR-A202'

    # 8. Open reconciliation exception (MISMATCH amount callback on A101 unpaid invoice)
    $mismatchQr = Invoke-Api -Method POST -Path "/invoices/$($invA101.id)/qr-payment" -Session $a101Session -Body @{
        requestId = 'DEMO-MISMATCH-A101'
    }
    $mismatchSig = Sign-QrCallback -EventId 'DEMO-EVT-MISMATCH-A101' -ProviderReference $mismatchQr.providerReference -SourceTransactionId 'SEPAY-MISMATCH-001' -Amount '500000' -Currency 'VND' -Status 'SUCCESS'
    $mismatchBody = [System.Text.Encoding]::UTF8.GetBytes((@{
        eventId             = 'DEMO-EVT-MISMATCH-A101'
        providerReference   = $mismatchQr.providerReference
        sourceTransactionId = 'SEPAY-MISMATCH-001'
        amount              = 500000
        currency            = 'VND'
        status              = 'SUCCESS'
    } | ConvertTo-Json -Compress))
    $null = Invoke-RestMethod -Uri "$baseUrl/payments/qr/callback" -Method Post -Headers @{ 'X-Payment-Signature' = $mismatchSig } -ContentType 'application/json; charset=utf-8' -Body $mismatchBody

    # 9. Voluntary Donation Campaigns (1 OPEN with 2 distinct households & 3 receipts, 1 CLOSED)
    $openCamp = Invoke-Api -Method POST -Path '/donation-campaigns' -Session $adminSession -Body @{
        name     = 'Quỹ Vì Biển Đảo & Mái Ấm Mùa Đông'
        purpose  = 'Quyên góp tự nguyện hỗ trợ gia đình khó khăn và công tác cộng đồng cư dân'
        startsOn = $today.AddDays(-5).ToString('yyyy-MM-dd')
        endsOn   = $today.AddDays(25).ToString('yyyy-MM-dd')
    }
    $null = Invoke-Api -Method POST -Path "/donation-campaigns/$($openCamp.id)/donations" -Session $staffSession -Body @{
        householdId = [long]$hA101.id
        amount      = 200000
        note        = 'Hộ A101 đóng góp lần 1'
    }
    $null = Invoke-Api -Method POST -Path "/donation-campaigns/$($openCamp.id)/donations" -Session $staffSession -Body @{
        householdId = [long]$hA101.id
        amount      = 300000
        note        = 'Hộ A101 ủng hộ bổ sung lần 2'
    }
    $null = Invoke-Api -Method POST -Path "/donation-campaigns/$($openCamp.id)/donations" -Session $staffSession -Body @{
        householdId = [long]$hA201.id
        amount      = 500000
        note        = 'Hộ A201 ủng hộ quỹ cộng đồng'
    }

    $closedCamp = Invoke-Api -Method POST -Path '/donation-campaigns' -Session $adminSession -Body @{
        name     = 'Ủng hộ đồng bào vùng lũ miền Trung'
        purpose  = 'Hỗ trợ khẩn cấp nhu yếu phẩm cho vùng chịu ảnh hưởng bão lũ'
        startsOn = $today.AddDays(-20).ToString('yyyy-MM-dd')
        endsOn   = $today.AddDays(-1).ToString('yyyy-MM-dd')
    }
    # Since closedCamp endsOn < today blocks API donate if past endDate, open with today then donate & close cleanly
    $closedCamp2 = Invoke-Api -Method POST -Path '/donation-campaigns' -Session $adminSession -Body @{
        name     = 'Quỹ Khuyến học BlueMoon 2026'
        purpose  = 'Khen thưởng học sinh giỏi con em cư dân tòa nhà'
        startsOn = $today.AddDays(-10).ToString('yyyy-MM-dd')
        endsOn   = $today.ToString('yyyy-MM-dd')
    }
    $null = Invoke-Api -Method POST -Path "/donation-campaigns/$($closedCamp2.id)/donations" -Session $staffSession -Body @{
        householdId = [long]$hA202.id
        amount      = 400000
        note        = 'Hộ A202 đóng góp quỹ khuyến học'
    }
    $null = Invoke-Api -Method POST -Path "/donation-campaigns/$($closedCamp2.id)/close" -Session $adminSession -Body @{}
    # Remove the empty closedCamp placeholder
    & $mysqlExe "--defaults-extra-file=$clientConfig" -D bluemoon -e "DELETE FROM donation_campaigns WHERE id=$($closedCamp.id);"

    Write-Host "`n=== TỔNG HỢP DỮ LIỆU ĐÃ NẠP VÀO DATABASE 'bluemoon' ===" -ForegroundColor Green
    & $mysqlExe "--defaults-extra-file=$clientConfig" -D bluemoon -e @"
SELECT 'apartments' AS bang, COUNT(*) AS so_luong FROM apartments
UNION ALL SELECT 'households (tong)', COUNT(*) FROM households
UNION ALL SELECT 'households (dang o)', COUNT(*) FROM households WHERE move_out_date IS NULL
UNION ALL SELECT 'households (da chuyen di)', COUNT(*) FROM households WHERE move_out_date IS NOT NULL
UNION ALL SELECT 'residents', COUNT(*) FROM residents
UNION ALL SELECT 'residence_registrations (ACTIVE)', COUNT(*) FROM residence_registrations WHERE status='ACTIVE'
UNION ALL SELECT 'residence_requests (PENDING)', COUNT(*) FROM residence_requests WHERE status='PENDING'
UNION ALL SELECT 'fee_periods', COUNT(*) FROM fee_periods
UNION ALL SELECT 'invoices (PAID)', COUNT(*) FROM invoices WHERE status='PAID'
UNION ALL SELECT 'invoices (UNPAID)', COUNT(*) FROM invoices WHERE status='UNPAID'
UNION ALL SELECT 'receipts', COUNT(*) FROM receipts
UNION ALL SELECT 'payment_events (MISMATCH)', COUNT(*) FROM payment_events WHERE disposition='MISMATCH'
UNION ALL SELECT 'donation_campaigns', COUNT(*) FROM donation_campaigns;
"@

    # Export backup to database/backups/demo_sample_v30.sql
    $backupDir = Join-Path $ProjectRoot 'database/backups'
    if (-not (Test-Path -LiteralPath $backupDir)) { New-Item -ItemType Directory -Path $backupDir -Force | Out-Null }
    $backupFile = Join-Path $backupDir 'demo_sample_v30.sql'
    & $mysqldumpExe "--defaults-extra-file=$clientConfig" --single-transaction --routines --triggers --set-gtid-purged=OFF --default-character-set=utf8mb4 "--result-file=$backupFile" bluemoon

    Write-Host "`n=== DANH SÁCH TÀI KHOẢN DEMO ĐĂNG NHẬP ===" -ForegroundColor Cyan
    Write-Host "1. ADMIN    : $adminUser / $adminPass"
    Write-Host "2. STAFF    : $staff01User / $staff01Pass (Trần Thị Minh Châu)"
    Write-Host "3. RESIDENT : $resA101User / $resA101Pass (Căn A101 - Nguyễn Minh Tuấn, còn 1 hóa đơn UNPAID + 1 ngoại lệ QR)"
    Write-Host "4. RESIDENT : $resA102User / $resA102Pass (Căn A102 - Trần Quốc Bảo, còn 1 hóa đơn UNPAID)"
    Write-Host "5. RESIDENT : $resA201User / $resA201Pass (Căn A201 - Lê Hoàng Nam)"
    Write-Host "6. RESIDENT : $resA202User / $resA202Pass (Căn A202 - Phạm Thị Ngọc Anh)"
    Write-Host "7. Hộ cũ A101 (đã chuyển đi): old_a101 / OldResident@2026"
    Write-Host "`nFile backup đã xuất: $backupFile"
} finally {
    if ($javaProcess -and -not $javaProcess.HasExited) {
        Stop-Process -Id $javaProcess.Id -Force -ErrorAction SilentlyContinue
    }
}
