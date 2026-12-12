param(
    [switch]$SkipBackendTests,
    [ValidatePattern('^red_english_railway_restore_[0-9]+$')]
    [string]$SourceDatabase = 'red_english_railway_restore_20261211134853'
)

$ErrorActionPreference = 'Stop'
$project = 'D:\my_code\english-center-1'
$mysqlDir = 'C:\Program Files\MySQL\MySQL Server 8.0\bin'
$mysql = Join-Path $mysqlDir 'mysql.exe'
$dump = Join-Path $mysqlDir 'mysqldump.exe'
$migration = Join-Path $project 'database\migrations\57-simplify-course-finance-workflows.sql'
foreach ($path in @($mysql,$dump,$migration)) {
    if (!(Test-Path -LiteralPath $path)) { throw "Required local QA file/tool is missing: $path" }
}

$suffix = (Get-Date -Format 'yyyyMMddHHmmss') + (Get-Random -Minimum 100 -Maximum 999)
$targetDatabase = "red_english_refactor_$suffix"
$testDatabase = "red_english_rehearsal_$suffix"
$installDatabase = "red_english_install_$suffix"
$rootSecure = Read-Host 'Enter local MySQL root password (hidden; never paste it into chat)' -AsSecureString
if ($rootSecure.Length -eq 0) { throw 'Local MySQL authentication is required.' }
$rootPtr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($rootSecure)
try { $rootPassword = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($rootPtr) }
finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($rootPtr); $rootSecure.Dispose() }

$oldMysqlPwd = [Environment]::GetEnvironmentVariable('MYSQL_PWD','Process')
$oldDemoUrl = [Environment]::GetEnvironmentVariable('DEMO_TEST_DB_URL','Process')
$oldDemoUser = [Environment]::GetEnvironmentVariable('DEMO_TEST_DB_USERNAME','Process')
$oldDemoPassword = [Environment]::GetEnvironmentVariable('DEMO_TEST_DB_PASSWORD','Process')
$oldSpringUrl = [Environment]::GetEnvironmentVariable('SPRING_DATASOURCE_URL','Process')
$oldSpringUser = [Environment]::GetEnvironmentVariable('SPRING_DATASOURCE_USERNAME','Process')
$oldSpringPassword = [Environment]::GetEnvironmentVariable('SPRING_DATASOURCE_PASSWORD','Process')
$oldQaPassword = [Environment]::GetEnvironmentVariable('LOCAL_QA_MYSQL_PASSWORD','Process')
$oldJavaHome = [Environment]::GetEnvironmentVariable('JAVA_HOME','Process')
$oldPath = [Environment]::GetEnvironmentVariable('Path','Process')
$dumpFiles = [System.Collections.Generic.List[string]]::new()
$targetCreated = $false
$testCreated = $false
$installCreated = $false

function Invoke-LocalMysql([string]$Database,[string]$Query) {
    $mysqlArgs = @('--protocol=TCP','--host=127.0.0.1','--port=3306','--user=root','--default-character-set=utf8mb4','--batch','--raw','--skip-column-names')
    if ($Database) { $mysqlArgs += @('--database',$Database) }
    $mysqlArgs += @('--execute',$Query)
    $result = & $mysql @mysqlArgs
    if ($LASTEXITCODE -ne 0) { throw "MySQL command failed against local schema $Database." }
    return ($result -join "`n").Trim()
}

function Get-Scalar([string]$Database,[string]$Query) {
    return (Invoke-LocalMysql $Database $Query).Trim()
}

function Invoke-MySqlFile([string]$Database,[string]$File) {
    $sourcePath = $File.Replace('\','/')
    $null = Invoke-LocalMysql $Database "source $sourcePath"
}

function Assert-Equal([string]$Label,[string]$Expected,[string]$Actual) {
    if ($Expected -ne $Actual) { throw "$Label mismatch: expected $Expected; found $Actual." }
    Write-Host "PASS $Label = $Actual"
}

function Get-ShiftLinkMetrics([string]$Database,[string]$ChildTable,[string]$Column,[string]$ParentTable,[string]$AmountColumn) {
    $sql = "SELECT COUNT(*),COALESCE(SUM(c.``$Column`` IS NOT NULL),0),COUNT(DISTINCT c.``$Column``),COALESCE(SUM(CASE WHEN c.``$Column`` IS NOT NULL THEN c.``$AmountColumn`` ELSE 0 END),0),COALESCE(SUM(CASE WHEN c.``$Column`` IS NOT NULL AND p.id IS NULL THEN 1 ELSE 0 END),0) FROM ``$ChildTable`` c LEFT JOIN ``$ParentTable`` p ON p.id=c.``$Column``;"
    $parts = (Get-Scalar $Database $sql) -split "`t"
    if ($parts.Count -ne 5) { throw "Could not read legacy cash-shift link metrics for $Database.$ChildTable.$Column." }
    return [pscustomobject]@{Rows=[int64]$parts[0];LinkedRows=[int64]$parts[1];DistinctShiftIds=[int64]$parts[2];LinkedAmount=[decimal]$parts[3];OrphanRows=[int64]$parts[4]}
}

function Assert-ShiftLinkPreserved([string]$Label,$Before,$After) {
    Assert-Equal "$Label rows" "$($Before.Rows)" "$($After.Rows)"
    Assert-Equal "$Label linked rows" "$($Before.LinkedRows)" "$($After.LinkedRows)"
    Assert-Equal "$Label distinct shift IDs" "$($Before.DistinctShiftIds)" "$($After.DistinctShiftIds)"
    Assert-Equal "$Label linked amount" "$($Before.LinkedAmount)" "$($After.LinkedAmount)"
    Assert-Equal "$Label orphan rows" '0' "$($After.OrphanRows)"
}

function Get-FkUsageMetrics([string]$Database,[string]$ChildTable,[string]$Column,[string]$ParentTable) {
    $sql = "SELECT COUNT(*),COALESCE(SUM(c.``$Column`` IS NOT NULL),0),COUNT(DISTINCT c.``$Column``),COALESCE(SUM(CASE WHEN c.``$Column`` IS NOT NULL AND p.id IS NULL THEN 1 ELSE 0 END),0) FROM ``$ChildTable`` c LEFT JOIN ``$ParentTable`` p ON p.id=c.``$Column``;"
    $parts = (Get-Scalar $Database $sql) -split "`t"
    if ($parts.Count -ne 4) { throw "Could not read legacy FK usage for $Database.$ChildTable.$Column." }
    return [pscustomobject]@{Rows=[int64]$parts[0];LinkedRows=[int64]$parts[1];DistinctParentIds=[int64]$parts[2];OrphanRows=[int64]$parts[3]}
}

function Assert-ForeignKeyIntegrity([string]$Database) {
    $raw = Invoke-LocalMysql '' "SELECT TABLE_NAME,CONSTRAINT_NAME,COLUMN_NAME,REFERENCED_TABLE_NAME,REFERENCED_COLUMN_NAME,ORDINAL_POSITION FROM information_schema.KEY_COLUMN_USAGE WHERE CONSTRAINT_SCHEMA='$Database' AND REFERENCED_TABLE_SCHEMA='$Database' AND REFERENCED_TABLE_NAME IS NOT NULL ORDER BY TABLE_NAME,CONSTRAINT_NAME,ORDINAL_POSITION;"
    $rows = @()
    foreach ($line in @($raw -split "`r?`n" | Where-Object { $_ })) { $rows += ,($line -split "`t") }
    $groups = @($rows | Group-Object { "$( $_[0] )`t$( $_[1] )" })
    $problems = [System.Collections.Generic.List[string]]::new()
    foreach ($group in $groups) {
        $parts = @($group.Group | Sort-Object { [int]$_[5] })
        $first = $parts[0]
        $child = $first[0]
        $constraint = $first[1]
        $parent = $first[3]
        $predicates = @($parts | ForEach-Object { "c.``$($_[2])`` IS NOT NULL" })
        $joins = @($parts | ForEach-Object { "p.``$($_[4])``=c.``$($_[2])``" })
        $query = "SELECT COUNT(*) FROM ``$Database``.``$child`` c WHERE $($predicates -join ' AND ') AND NOT EXISTS (SELECT 1 FROM ``$Database``.``$parent`` p WHERE $($joins -join ' AND '));"
        $orphanCount = Get-Scalar '' $query
        if ([int64]$orphanCount -gt 0) { $problems.Add("$child.$constraint has $orphanCount orphan rows") }
    }
    if ($problems.Count) { throw "Foreign-key integrity failed in ${Database}: $($problems -join '; ')." }
    Write-Host ("PASS FK integrity: {0} constraints checked; 0 orphan rows in {1}." -f $groups.Count,$Database)
}

function New-DatabaseClone([string]$Source,[string]$Target) {
    $file = Join-Path $env:TEMP "$Target.sql"
    $dumpFiles.Add($file)
    & $dump --protocol=TCP --host=127.0.0.1 --port=3306 --user=root --single-transaction --routines --triggers --events --hex-blob --set-gtid-purged=OFF --no-tablespaces "--result-file=$file" $Source
    if ($LASTEXITCODE -ne 0 -or !(Test-Path -LiteralPath $file) -or (Get-Item -LiteralPath $file).Length -eq 0) {
        throw "Could not make a local snapshot of $Source."
    }
    Invoke-MySqlFile $Target $file
    Remove-Item -LiteralPath $file -Force
    $dumpFiles.Remove($file)
}

try {
    $env:MYSQL_PWD = $rootPassword
    $appCodeFiles = @(
        Get-ChildItem (Join-Path $project 'src\main\java') -Recurse -Filter '*.java'
        Get-ChildItem (Join-Path $project 'frontend\src') -Recurse -File | Where-Object { $_.Extension -in @('.js','.jsx','.ts','.tsx') }
    )
    $retiredStoragePattern = '(?i)(legacy_ca_thu_tien_archive|legacy_ma_ca_thu_tien_archive|(?<![A-Za-z0-9_])(ca_thu_tien|ma_ca_thu_tien|refund_shift_id|shift_id|hoc_phan|module_id|noi_dung_lop|bai_nop|deferred_course_order|cash_handover_batch|cash_handover_cashbook|cash_handover_batch_item|ma_giam_gia_khoa_hoc|giam_thi_ky_thi|app_notification|canh_bao_chuyen_can)(?![A-Za-z0-9_]))'
    $retiredCodeHits = @($appCodeFiles | Where-Object { Select-String -LiteralPath $_.FullName -Pattern $retiredStoragePattern -Quiet })
    if ($retiredCodeHits.Count) { throw "New application code still references retired/archived workflows: $(($retiredCodeHits | ForEach-Object FullName) -join ', ')." }
    Write-Host 'PASS live Java/React source does not read or write the retired cash-shift, module, online-homework, batch-handover, deferred-order, coupon-scope, multi-invigilator, or old-notification tables.'

    $schemaChecks = Get-Scalar '' "SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA='$sourceDatabase' AND TABLE_NAME IN ('dang_ky_hoc_phan','hoc_phan','chi_tiet_hoa_don','app_notification','demo_class_clock','demo_member','demo_payment_audit') AND TABLE_TYPE='BASE TABLE';"
    if ($schemaChecks -ne '7') { throw "Expected the local M56 restored schema $sourceDatabase was not found or is incomplete; no clone was created." }

    $sourceCounts = [ordered]@{}
    foreach ($table in @('dang_ky_hoc_phan','hoa_don','chi_tiet_hoa_don','giao_dich','ket_qua_cuoi_khoa','chung_chi','hoan_tien_demo','hoc_phan','noi_dung_lop','bai_nop','ma_giam_gia','ma_giam_gia_khoa_hoc','deferred_course_order','thong_bao','app_notification','canh_bao_chuyen_can','cash_handover_batch','cash_handover_batch_item','cash_handover_cashbook','ma_don_hien_thi','giam_thi_ky_thi')) {
        $sourceCounts[$table] = Get-Scalar $sourceDatabase "SELECT COUNT(*) FROM ``$table``;"
    }
    Write-Host 'SOURCE legacy-table row counts:'
    foreach ($table in @('hoc_phan','noi_dung_lop','bai_nop','deferred_course_order','ma_giam_gia_khoa_hoc','ma_don_hien_thi','giam_thi_ky_thi','cash_handover_batch','cash_handover_batch_item','cash_handover_cashbook','thong_bao','app_notification','canh_bao_chuyen_can')) {
        Write-Host ("  {0}: {1}" -f $table,$sourceCounts[$table])
    }
    $sourceDue = Get-Scalar $sourceDatabase 'SELECT COALESCE(SUM(total_due),0) FROM hoa_don;'
    $sourcePaid = Get-Scalar $sourceDatabase 'SELECT COALESCE(SUM(total_paid),0) FROM hoa_don;'
    $sourceLedgerRows = Get-Scalar $sourceDatabase 'SELECT COUNT(*) FROM giao_dich;'
    $sourceLedgerAmount = Get-Scalar $sourceDatabase 'SELECT COALESCE(SUM(amount),0) FROM giao_dich;'
    foreach ($table in @('ca_thu_tien','ma_ca_thu_tien')) {
        $exists = Get-Scalar '' "SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA='$sourceDatabase' AND TABLE_NAME='$table' AND TABLE_TYPE='BASE TABLE';"
        if ($exists -eq '1') { $sourceCounts[$table] = Get-Scalar $sourceDatabase "SELECT COUNT(*) FROM $table;" }
    }
    $sourceCashShiftFkCount = Get-Scalar '' "SELECT COUNT(*) FROM information_schema.KEY_COLUMN_USAGE WHERE CONSTRAINT_SCHEMA='$sourceDatabase' AND REFERENCED_TABLE_SCHEMA='$sourceDatabase' AND REFERENCED_TABLE_NAME IN ('ca_thu_tien','ma_ca_thu_tien');"
    $sourcePhysicalCount = Get-Scalar '' "SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA='$sourceDatabase' AND TABLE_TYPE='BASE TABLE';"
    $sourceViewCount = Get-Scalar '' "SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA='$sourceDatabase' AND TABLE_TYPE='VIEW';"
    Write-Host ("SOURCE physical objects: {0} base tables, {1} views. Table renames will not count as physical reduction." -f $sourcePhysicalCount,$sourceViewCount)
    Assert-ForeignKeyIntegrity $sourceDatabase
    $sourceCashShiftLinks = [ordered]@{}
    foreach ($spec in @(
        @{Name='receipt refund-shift link';Table='bien_nhan_thanh_toan';Column='refund_shift_id';Amount='adjustment_refund'},
        @{Name='transaction shift link';Table='giao_dich';Column='shift_id';Amount='amount'},
        @{Name='refund shift link';Table='hoan_tien_demo';Column='shift_id';Amount='amount'}
    )) {
        $sourceCashShiftLinks[$spec.Name] = Get-ShiftLinkMetrics $sourceDatabase $spec.Table $spec.Column 'ca_thu_tien' $spec.Amount
        $metric = $sourceCashShiftLinks[$spec.Name]
        Write-Host ("SOURCE {0}: {1} rows; {2} linked; {3} distinct cash shifts; linked amount {4}; orphans {5}" -f $spec.Name,$metric.Rows,$metric.LinkedRows,$metric.DistinctShiftIds,$metric.LinkedAmount,$metric.OrphanRows)
        if ($metric.OrphanRows -ne 0) { throw "Source contains orphan cash-shift references in $($spec.Table).$($spec.Column)." }
    }
    $dropEmptyCashShiftStorage = ([int64]$sourceCounts['ca_thu_tien'] -eq 0) -and ([int64]$sourceCounts['ma_ca_thu_tien'] -eq 0) -and (@($sourceCashShiftLinks.Values | Where-Object { $_.LinkedRows -gt 0 }).Count -eq 0)
    Write-Host ("SOURCE cash-shift storage: ca_thu_tien={0} rows; ma_ca_thu_tien={1} rows; FK constraints={2}" -f $(if($sourceCounts.Contains('ca_thu_tien')){$sourceCounts['ca_thu_tien']}else{'table absent'}),$(if($sourceCounts.Contains('ma_ca_thu_tien')){$sourceCounts['ma_ca_thu_tien']}else{'table absent'}),$sourceCashShiftFkCount)
    $sourceModuleLinks = [ordered]@{}
    foreach ($spec in @(
        @{Name='class-to-module link';Table='lop_hoc';Column='module_id'},
        @{Name='final-result-to-module link';Table='ket_qua_cuoi_khoa';Column='module_id'}
    )) {
        $sourceModuleLinks[$spec.Name] = Get-FkUsageMetrics $sourceDatabase $spec.Table $spec.Column 'hoc_phan'
        $metric = $sourceModuleLinks[$spec.Name]
        Write-Host ("SOURCE {0}: {1} rows; {2} linked; {3} distinct modules; orphans {4}" -f $spec.Name,$metric.Rows,$metric.LinkedRows,$metric.DistinctParentIds,$metric.OrphanRows)
        if ($metric.OrphanRows -ne 0) { throw "Source contains orphan module references in $($spec.Table).$($spec.Column)." }
    }
    Write-Host ("SOURCE old-module storage: hoc_phan={0} rows" -f $sourceCounts['hoc_phan'])
    $moduleAudit = Invoke-LocalMysql $sourceDatabase "SELECT CONCAT_WS(' | ',CONCAT('course=',COALESCE(k.name,'(null)')),CONCAT('course tuition=',COALESCE(k.tuition,'(null)')),CONCAT('course hours=',COALESCE(k.duration_hours,'(null)')),CONCAT('offering=',COALESCE(m.name,'(null)')),CONCAT('order=',COALESCE(m.sequence_number,'(null)')),CONCAT('offering tuition=',COALESCE(m.tuition,'(null)')),CONCAT('offering hours=',COALESCE(m.duration_hours,'(null)')),CONCAT('offering status=',COALESCE(m.status,'(null)')),CONCAT('linked classes=',COUNT(DISTINCT c.id)),CONCAT('class codes=',COALESCE(GROUP_CONCAT(DISTINCT c.class_code ORDER BY c.class_code SEPARATOR ', '),'(none)'))) FROM hoc_phan m JOIN khoa_hoc k ON k.id=m.course_id LEFT JOIN lop_hoc c ON c.module_id=m.id GROUP BY m.id,k.name,k.tuition,k.duration_hours,m.name,m.sequence_number,m.tuition,m.duration_hours,m.status ORDER BY k.name,m.sequence_number;"
    Write-Host 'SOURCE offering-to-class transfer audit:'
    foreach ($line in @($moduleAudit -split "`r?`n" | Where-Object { $_ })) { Write-Host "  $line" }

    Invoke-LocalMysql '' "CREATE DATABASE ``$targetDatabase`` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"
    $targetCreated = $true
    New-DatabaseClone $sourceDatabase $targetDatabase
    Write-Host "Applying migration 57 only to isolated schema $targetDatabase..."
    Invoke-MySqlFile $targetDatabase $migration

    Assert-Equal 'enrollment row count' $sourceCounts['dang_ky_hoc_phan'] (Get-Scalar $targetDatabase 'SELECT COUNT(*) FROM dang_ky_hoc;')
    Assert-Equal 'invoice row count' $sourceCounts['hoa_don'] (Get-Scalar $targetDatabase 'SELECT COUNT(*) FROM hoa_don;')
    Assert-Equal 'merged invoice-detail rows' $sourceCounts['chi_tiet_hoa_don'] (Get-Scalar $targetDatabase 'SELECT COUNT(*) FROM hoa_don WHERE legacy_detail_id IS NOT NULL;')
    Assert-Equal 'transaction ledger row count' $sourceLedgerRows (Get-Scalar $targetDatabase 'SELECT COUNT(*) FROM giao_dich;')
    Assert-Equal 'transaction ledger amount' $sourceLedgerAmount (Get-Scalar $targetDatabase 'SELECT COALESCE(SUM(amount),0) FROM giao_dich;')
    Assert-Equal 'invoice due total' $sourceDue (Get-Scalar $targetDatabase 'SELECT COALESCE(SUM(total_due),0) FROM hoa_don;')
    Assert-Equal 'invoice paid total' $sourcePaid (Get-Scalar $targetDatabase 'SELECT COALESCE(SUM(total_paid),0) FROM hoa_don;')
    Assert-Equal 'final-result rows' $sourceCounts['ket_qua_cuoi_khoa'] (Get-Scalar $targetDatabase 'SELECT COUNT(*) FROM ket_qua_cuoi_khoa;')
    Assert-Equal 'certificate rows' $sourceCounts['chung_chi'] (Get-Scalar $targetDatabase 'SELECT COUNT(*) FROM chung_chi;')
    Assert-Equal 'refund rows' $sourceCounts['hoan_tien_demo'] (Get-Scalar $targetDatabase 'SELECT COUNT(*) FROM hoan_tien;')
    $sourceClassRows = Get-Scalar $sourceDatabase 'SELECT COUNT(*) FROM lop_hoc;'
    Assert-Equal 'class row count' $sourceClassRows (Get-Scalar $targetDatabase 'SELECT COUNT(*) FROM lop_hoc;')
    Assert-Equal 'class offering/course attributes transferred without mismatches' '0' (Get-Scalar '' "SELECT COUNT(*) FROM ``$sourceDatabase``.lop_hoc s JOIN ``$sourceDatabase``.hoc_phan m ON m.id=s.module_id LEFT JOIN ``$targetDatabase``.lop_hoc t ON t.id=s.id WHERE t.id IS NULL OR NOT (t.course_id <=> m.course_id) OR NOT (t.class_name <=> m.name) OR NOT (t.class_sequence <=> m.sequence_number) OR NOT (t.tuition <=> m.tuition) OR NOT (t.duration_hours <=> m.duration_hours) OR NOT (t.offering_status <=> m.status);")
    Assert-Equal 'final results point to the original course without module IDs' '0' (Get-Scalar '' "SELECT COUNT(*) FROM ``$sourceDatabase``.ket_qua_cuoi_khoa s JOIN ``$sourceDatabase``.hoc_phan m ON m.id=s.module_id LEFT JOIN ``$targetDatabase``.ket_qua_cuoi_khoa t ON t.enrollment_id=s.enrollment_id WHERE t.enrollment_id IS NULL OR NOT (t.course_id <=> m.course_id);")
    Assert-Equal 'hoc_phan and archive tables removed' '0' (Get-Scalar '' "SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA='$targetDatabase' AND TABLE_TYPE='BASE TABLE' AND TABLE_NAME IN ('hoc_phan','legacy_hoc_phan_archive');")
    Assert-Equal 'module identifier columns removed' '0' (Get-Scalar '' "SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA='$targetDatabase' AND COLUMN_NAME IN ('module_id','legacy_module_id');")
    Assert-Equal 'foreign keys to module tables removed' '0' (Get-Scalar '' "SELECT COUNT(*) FROM information_schema.KEY_COLUMN_USAGE WHERE CONSTRAINT_SCHEMA='$targetDatabase' AND REFERENCED_TABLE_SCHEMA='$targetDatabase' AND REFERENCED_TABLE_NAME IN ('hoc_phan','legacy_hoc_phan_archive');")
    foreach ($archive in @(
        @{Source='noi_dung_lop';Target='legacy_noi_dung_lop_archive';Label='lesson-content'},
        @{Source='bai_nop';Target='legacy_bai_nop_archive';Label='homework'},
        @{Source='deferred_course_order';Target='legacy_deferred_course_order_archive';Label='deferred-order'}
    )) {
        if ([int64]$sourceCounts[$archive.Source] -gt 0) {
            Assert-Equal "archived $($archive.Label) rows" $sourceCounts[$archive.Source] (Get-Scalar $targetDatabase "SELECT COUNT(*) FROM ``$($archive.Target)``;")
        } else {
            Assert-Equal "empty $($archive.Source) omitted from archives" '0' (Get-Scalar '' "SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA='$targetDatabase' AND TABLE_TYPE='BASE TABLE' AND TABLE_NAME='$($archive.Target)';")
        }
    }
    Assert-Equal 'archived coupon-scope rows' "$([int64]$sourceCounts['ma_giam_gia_khoa_hoc'] + [int64](Get-Scalar $sourceDatabase 'SELECT COUNT(*) FROM ma_giam_gia;'))" (Get-Scalar $targetDatabase 'SELECT COUNT(*) FROM legacy_coupon_scope_archive;')
    Assert-Equal 'legacy student-notice rows' $sourceCounts['thong_bao'] (Get-Scalar $targetDatabase "SELECT COUNT(*) FROM thong_bao WHERE event_key LIKE 'legacy-%';")
    Assert-Equal 'cash-batch item rows' $sourceCounts['cash_handover_batch_item'] (Get-Scalar $targetDatabase 'SELECT COUNT(*) FROM cash_handover WHERE legacy_batch_id IS NOT NULL;')
    Assert-Equal 'cash-batch identities preserved' $sourceCounts['cash_handover_batch'] (Get-Scalar $targetDatabase 'SELECT COUNT(DISTINCT legacy_batch_id) FROM cash_handover WHERE legacy_batch_id IS NOT NULL;')
    Assert-Equal 'cashbook-entry identities preserved' $sourceCounts['cash_handover_cashbook'] (Get-Scalar $targetDatabase 'SELECT COUNT(DISTINCT legacy_cashbook_entry_id) FROM cash_handover WHERE legacy_cashbook_entry_id IS NOT NULL;')
    Assert-Equal 'legacy display-number mappings have no mismatches' '0' (Get-Scalar '' "SELECT COUNT(*) FROM ``$sourceDatabase``.ma_don_hien_thi m JOIN ``$targetDatabase``.don_thanh_toan o ON o.order_code=m.order_code WHERE NOT (o.display_number <=> m.display_number);")
    Assert-Equal 'legacy exam-invigilator rows have no mismatches' '0' (Get-Scalar '' "SELECT COUNT(*) FROM ``$sourceDatabase``.giam_thi_ky_thi g LEFT JOIN ``$targetDatabase``.lich_thi x ON x.id=g.exam_id WHERE x.id IS NULL OR NOT (x.invigilator_id <=> g.employee_id);")
    if ($dropEmptyCashShiftStorage) {
        Assert-Equal 'empty cash-shift parent tables removed' '0' (Get-Scalar '' "SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA='$targetDatabase' AND TABLE_TYPE='BASE TABLE' AND TABLE_NAME IN ('ca_thu_tien','ma_ca_thu_tien','legacy_ca_thu_tien_archive','legacy_ma_ca_thu_tien_archive');")
        Assert-Equal 'empty cash-shift foreign keys removed' '0' (Get-Scalar '' "SELECT COUNT(*) FROM information_schema.KEY_COLUMN_USAGE WHERE CONSTRAINT_SCHEMA='$targetDatabase' AND REFERENCED_TABLE_SCHEMA='$targetDatabase' AND REFERENCED_TABLE_NAME IN ('ca_thu_tien','ma_ca_thu_tien','legacy_ca_thu_tien_archive','legacy_ma_ca_thu_tien_archive');")
        Assert-Equal 'unused cash-shift link columns removed' '0' (Get-Scalar '' "SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA='$targetDatabase' AND ((TABLE_NAME='bien_nhan_thanh_toan' AND COLUMN_NAME='refund_shift_id') OR (TABLE_NAME='giao_dich' AND COLUMN_NAME='shift_id') OR (TABLE_NAME='hoan_tien' AND COLUMN_NAME='shift_id'));")
    } else {
        if ($sourceCounts.Contains('ca_thu_tien')) {
            Assert-Equal 'archived cash-shift rows' $sourceCounts['ca_thu_tien'] (Get-Scalar $targetDatabase 'SELECT COUNT(*) FROM legacy_ca_thu_tien_archive;')
        }
        if ($sourceCounts.Contains('ma_ca_thu_tien')) {
            Assert-Equal 'archived cash-shift-code rows' $sourceCounts['ma_ca_thu_tien'] (Get-Scalar $targetDatabase 'SELECT COUNT(*) FROM legacy_ma_ca_thu_tien_archive;')
        }
        foreach ($spec in @(
            @{Name='receipt refund-shift link';Table='bien_nhan_thanh_toan';Column='refund_shift_id';Amount='adjustment_refund';TargetTable='bien_nhan_thanh_toan'},
            @{Name='transaction shift link';Table='giao_dich';Column='shift_id';Amount='amount';TargetTable='giao_dich'},
            @{Name='refund shift link';Table='hoan_tien_demo';Column='shift_id';Amount='amount';TargetTable='hoan_tien'}
        )) {
            $after = Get-ShiftLinkMetrics $targetDatabase $spec.TargetTable $spec.Column 'legacy_ca_thu_tien_archive' $spec.Amount
            Assert-ShiftLinkPreserved $spec.Name $sourceCashShiftLinks[$spec.Name] $after
        }
    }
    $targetCashShiftFkCount = Get-Scalar '' "SELECT COUNT(*) FROM information_schema.KEY_COLUMN_USAGE WHERE CONSTRAINT_SCHEMA='$targetDatabase' AND REFERENCED_TABLE_SCHEMA='$targetDatabase' AND REFERENCED_TABLE_NAME IN ('legacy_ca_thu_tien_archive','legacy_ma_ca_thu_tien_archive');"
    if ($dropEmptyCashShiftStorage) {
        Assert-Equal 'cash-shift foreign-key rows removed' '0' (Get-Scalar '' "SELECT COUNT(*) FROM information_schema.KEY_COLUMN_USAGE WHERE CONSTRAINT_SCHEMA='$targetDatabase' AND REFERENCED_TABLE_NAME IN ('legacy_ca_thu_tien_archive','legacy_ma_ca_thu_tien_archive');")
    } else {
        Assert-Equal 'cash-shift foreign-key rows preserved' $sourceCashShiftFkCount $targetCashShiftFkCount
    }
    Assert-ForeignKeyIntegrity $targetDatabase
    foreach ($view in @('class_business_time','report_giao_dich','report_bien_nhan','report_hoan_tien','report_sepay')) {
        Assert-Equal "view $view is queryable" '0' (Get-Scalar $targetDatabase "SELECT COUNT(*) FROM ``$view`` WHERE 1=0;")
    }

    $leftovers = Get-Scalar $targetDatabase "SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() AND TABLE_TYPE='BASE TABLE' AND TABLE_NAME IN ('hoc_phan','legacy_hoc_phan_archive','chi_tiet_hoa_don','dang_ky_hoc_phan','hoan_tien_demo','giam_thi_ky_thi','cash_handover_batch','cash_handover_batch_item','cash_handover_cashbook','ma_giam_gia_khoa_hoc','app_notification','canh_bao_chuyen_can','bai_nop','noi_dung_lop','deferred_course_order','ca_thu_tien','ma_ca_thu_tien');"
    Assert-Equal 'removed live legacy tables' '0' $leftovers
    $targetPhysicalCount = Get-Scalar '' "SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA='$targetDatabase' AND TABLE_TYPE='BASE TABLE';"
    $targetViewCount = Get-Scalar '' "SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA='$targetDatabase' AND TABLE_TYPE='VIEW';"
    Write-Host ("M57 physical result: {0} base tables, {1} views (source: {2} base tables, {3} views; physical net change: {4})." -f $targetPhysicalCount,$targetViewCount,$sourcePhysicalCount,$sourceViewCount,([int]$targetPhysicalCount-[int]$sourcePhysicalCount))
    Write-Host ("AUDIT legacy tables: all old offering fields were transferred to their linked class/course rows and hoc_phan was removed without an archive; empty cash shifts dropped: {0}. Other retired workflows are classified from copied row counts above." -f $dropEmptyCashShiftStorage)
    Write-Host "M57 passed isolated data-preservation checks. Schema retained for review: $targetDatabase"

    if (!$SkipBackendTests) {
        Invoke-LocalMysql '' "CREATE DATABASE ``$testDatabase`` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"
        $testCreated = $true
        New-DatabaseClone $targetDatabase $testDatabase
        $jdbcUrl = "jdbc:mysql://127.0.0.1:3306/${testDatabase}?useSSL=false&characterEncoding=UTF-8&serverTimezone=Asia/Ho_Chi_Minh&allowPublicKeyRetrieval=true"
        $env:SPRING_DATASOURCE_URL = $jdbcUrl
        $env:SPRING_DATASOURCE_USERNAME = 'root'
        $env:SPRING_DATASOURCE_PASSWORD = $rootPassword
        $env:DEMO_TEST_DB_URL = $jdbcUrl
        $env:DEMO_TEST_DB_USERNAME = 'root'
        $env:DEMO_TEST_DB_PASSWORD = $rootPassword
        if ($env:DEMO_TEST_DB_URL -notmatch '^jdbc:mysql://127\.0\.0\.1:3306/red_english_rehearsal_[A-Za-z0-9_]+\?') {
            throw 'The isolated demonstration test URL does not name its rehearsal schema; backend tests were not started.'
        }
        if ([string]::IsNullOrWhiteSpace($env:DEMO_TEST_DB_PASSWORD)) {
            throw 'The isolated demonstration test password is missing; backend tests were not started.'
        }
        $env:LOCAL_QA_MYSQL_PASSWORD = $rootPassword
        $env:JAVA_HOME = 'C:\Program Files\Java\jdk-25.0.3'
        $env:Path = "$env:JAVA_HOME\bin;$env:Path"
        Push-Location $project
        try {
            # Windows locks a running JAR. Stop only this isolated QA application,
            # identified by both its executable JAR and local QA session metadata.
            $qaSessionFile = 'C:\Users\MyLaptop\Documents\ChatGPT\english-center\local-test-current\refactor-web-qa-session.json'
            if (Test-Path -LiteralPath $qaSessionFile) {
                $qaSession = Get-Content -LiteralPath $qaSessionFile -Raw | ConvertFrom-Json
                if ($qaSession.schema -notmatch '^red_english_webqa_[0-9]+$' -or $qaSession.url -ne 'http://127.0.0.1:8080') {
                    throw 'Unexpected QA session metadata; no process was stopped.'
                }
                $qaProcess = Get-CimInstance Win32_Process -Filter ('ProcessId=' + [int]$qaSession.pid)
                if ($qaProcess) {
                    $expectedJar = Join-Path $project 'target\english-center-0.0.1-SNAPSHOT.jar'
                    if ($qaProcess.Name -ne 'java.exe' -or $qaProcess.CommandLine -notmatch [regex]::Escape($expectedJar)) {
                        throw 'QA session PID belongs to a different process; no process was stopped.'
                    }
                    Stop-Process -Id $qaProcess.ProcessId -Force
                    Wait-Process -Id $qaProcess.ProcessId -ErrorAction SilentlyContinue
                    Write-Host 'Stopped the isolated web QA server before Maven clean. Restart it after verification.'
                }
            }
            & .\mvnw.cmd -B -Pproduction-web '-Dcash.test.port=3306' '-Droom.test.port=3306' clean verify
            if ($LASTEXITCODE -ne 0) { throw 'Backend verify failed on the isolated post-migration clone. Review target/surefire-reports.' }
        } finally { Pop-Location }
        [xml]$demoReport = Get-Content -Raw (Join-Path $project 'target/surefire-reports/TEST-vn.edu.center.service.DemonstrationMySqlTest.xml')
        if ([int]$demoReport.testsuite.tests -ne 1 -or [int]$demoReport.testsuite.skipped -ne 0 -or [int]$demoReport.testsuite.failures -ne 0 -or [int]$demoReport.testsuite.errors -ne 0) {
            throw 'DemonstrationMySqlTest did not run and pass on the post-migration clone.'
        }
        $testReports = Get-ChildItem (Join-Path $project 'target/surefire-reports') -Filter 'TEST-*.xml'
        $totals = [pscustomobject]@{Tests=0;Failures=0;Errors=0;Skipped=0}
        foreach ($report in $testReports) {
            [xml]$xml = Get-Content -Raw $report.FullName
            if ($xml.testsuite) { $totals.Tests += [int]$xml.testsuite.tests; $totals.Failures += [int]$xml.testsuite.failures; $totals.Errors += [int]$xml.testsuite.errors; $totals.Skipped += [int]$xml.testsuite.skipped }
        }
        if ($totals.Failures -ne 0 -or $totals.Errors -ne 0 -or $totals.Skipped -ne 0) { throw "Backend QA was incomplete: $($totals.Tests) tests, $($totals.Failures) failures, $($totals.Errors) errors, $($totals.Skipped) skipped." }
        Write-Host ("Backend verify passed: {0} tests, 0 failures, 0 errors, 0 skipped. Test clone: {1}" -f $totals.Tests,$testDatabase)
    }
    $docExporter = Join-Path $project 'database\tools\Export-Refactor-Schema-Docs.ps1'
    if (!(Test-Path -LiteralPath $docExporter)) { throw 'Schema documentation exporter is missing.' }
    & $docExporter -SchemaName $targetDatabase -SourceSchemaName $sourceDatabase
    $installer = Join-Path $project 'database\docs\refactored\english-center-refactored.sql'
    if (!(Test-Path -LiteralPath $installer)) { throw 'Schema installer generated from the migrated clone is missing.' }
    Invoke-LocalMysql '' "CREATE DATABASE ``$installDatabase`` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"
    $installCreated = $true
    Invoke-MySqlFile $installDatabase $installer
    $targetObjectSignature = Get-Scalar '' "SET SESSION group_concat_max_len=16777216; SELECT COALESCE(GROUP_CONCAT(CONCAT(TABLE_TYPE,':',TABLE_NAME) ORDER BY TABLE_TYPE,TABLE_NAME SEPARATOR '|'),'') FROM information_schema.TABLES WHERE TABLE_SCHEMA='$targetDatabase';"
    $installObjectSignature = Get-Scalar '' "SET SESSION group_concat_max_len=16777216; SELECT COALESCE(GROUP_CONCAT(CONCAT(TABLE_TYPE,':',TABLE_NAME) ORDER BY TABLE_TYPE,TABLE_NAME SEPARATOR '|'),'') FROM information_schema.TABLES WHERE TABLE_SCHEMA='$installDatabase';"
    Assert-Equal 'fresh-install table/view names match migrated schema' $targetObjectSignature $installObjectSignature
    $targetColumnSignature = Get-Scalar '' "SET SESSION group_concat_max_len=16777216; SELECT SHA2(COALESCE(GROUP_CONCAT(CONCAT(TABLE_NAME,':',ORDINAL_POSITION,':',COLUMN_NAME,':',COLUMN_TYPE,':',IS_NULLABLE,':',COALESCE(COLUMN_DEFAULT,'<NULL>'),':',EXTRA) ORDER BY TABLE_NAME,ORDINAL_POSITION SEPARATOR '|'),''),256) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA='$targetDatabase';"
    $installColumnSignature = Get-Scalar '' "SET SESSION group_concat_max_len=16777216; SELECT SHA2(COALESCE(GROUP_CONCAT(CONCAT(TABLE_NAME,':',ORDINAL_POSITION,':',COLUMN_NAME,':',COLUMN_TYPE,':',IS_NULLABLE,':',COALESCE(COLUMN_DEFAULT,'<NULL>'),':',EXTRA) ORDER BY TABLE_NAME,ORDINAL_POSITION SEPARATOR '|'),''),256) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA='$installDatabase';"
    Assert-Equal 'fresh-install column signature matches migrated schema' $targetColumnSignature $installColumnSignature
    $targetFkSignature = Get-Scalar '' "SET SESSION group_concat_max_len=16777216; SELECT SHA2(COALESCE(GROUP_CONCAT(CONCAT(TABLE_NAME,':',CONSTRAINT_NAME,':',COLUMN_NAME,':',REFERENCED_TABLE_NAME,':',REFERENCED_COLUMN_NAME,':',ORDINAL_POSITION) ORDER BY TABLE_NAME,CONSTRAINT_NAME,ORDINAL_POSITION SEPARATOR '|'),''),256) FROM information_schema.KEY_COLUMN_USAGE WHERE CONSTRAINT_SCHEMA='$targetDatabase' AND REFERENCED_TABLE_NAME IS NOT NULL;"
    $installFkSignature = Get-Scalar '' "SET SESSION group_concat_max_len=16777216; SELECT SHA2(COALESCE(GROUP_CONCAT(CONCAT(TABLE_NAME,':',CONSTRAINT_NAME,':',COLUMN_NAME,':',REFERENCED_TABLE_NAME,':',REFERENCED_COLUMN_NAME,':',ORDINAL_POSITION) ORDER BY TABLE_NAME,CONSTRAINT_NAME,ORDINAL_POSITION SEPARATOR '|'),''),256) FROM information_schema.KEY_COLUMN_USAGE WHERE CONSTRAINT_SCHEMA='$installDatabase' AND REFERENCED_TABLE_NAME IS NOT NULL;"
    Assert-Equal 'fresh-install FK signature matches migrated schema' $targetFkSignature $installFkSignature
    Assert-ForeignKeyIntegrity $installDatabase
    Write-Host "Fresh install smoke test passed. Empty schema retained for review: $installDatabase"
    Write-Host 'No Railway service, remote database, repository branch, or production environment was changed.'
}
finally {
    foreach ($file in $dumpFiles) { if (Test-Path -LiteralPath $file) { Remove-Item -LiteralPath $file -Force } }
    [Environment]::SetEnvironmentVariable('MYSQL_PWD',$oldMysqlPwd,'Process')
    [Environment]::SetEnvironmentVariable('DEMO_TEST_DB_URL',$oldDemoUrl,'Process')
    [Environment]::SetEnvironmentVariable('DEMO_TEST_DB_USERNAME',$oldDemoUser,'Process')
    [Environment]::SetEnvironmentVariable('DEMO_TEST_DB_PASSWORD',$oldDemoPassword,'Process')
    [Environment]::SetEnvironmentVariable('SPRING_DATASOURCE_URL',$oldSpringUrl,'Process')
    [Environment]::SetEnvironmentVariable('SPRING_DATASOURCE_USERNAME',$oldSpringUser,'Process')
    [Environment]::SetEnvironmentVariable('SPRING_DATASOURCE_PASSWORD',$oldSpringPassword,'Process')
    [Environment]::SetEnvironmentVariable('LOCAL_QA_MYSQL_PASSWORD',$oldQaPassword,'Process')
    [Environment]::SetEnvironmentVariable('JAVA_HOME',$oldJavaHome,'Process')
    [Environment]::SetEnvironmentVariable('Path',$oldPath,'Process')
    Remove-Variable rootPassword,rootPtr -ErrorAction SilentlyContinue
}
