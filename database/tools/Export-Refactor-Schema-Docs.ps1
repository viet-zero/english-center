param(
    [Parameter(Mandatory=$true)][string]$SchemaName,
    [string]$SourceSchemaName = 'red_english_railway_restore_20261211134853',
    [string]$OutputDirectory = 'D:\my_code\english-center-1\database\docs\refactored'
)

$ErrorActionPreference = 'Stop'
if ($SchemaName -notmatch '^[A-Za-z0-9_]+$') { throw 'SchemaName contains unsupported characters.' }
if ($SourceSchemaName -notmatch '^[A-Za-z0-9_]+$') { throw 'SourceSchemaName contains unsupported characters.' }
$mysqlDir = 'C:\Program Files\MySQL\MySQL Server 8.0\bin'
$mysql = Join-Path $mysqlDir 'mysql.exe'
$dump = Join-Path $mysqlDir 'mysqldump.exe'
if (!(Test-Path -LiteralPath $mysql) -or !(Test-Path -LiteralPath $dump)) { throw 'Local MySQL client tools were not found.' }
if ([string]::IsNullOrEmpty($env:MYSQL_PWD)) {
    $secure = Read-Host 'Enter local MySQL password (hidden; do not paste it into chat)' -AsSecureString
    if ($secure.Length -eq 0) { throw 'Local MySQL authentication is required.' }
    $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
    try { $env:MYSQL_PWD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr); $secure.Dispose() }
}
New-Item -ItemType Directory -Force -Path $OutputDirectory | Out-Null

function Invoke-Query([string]$Sql) {
    $args = @('--protocol=TCP','--host=127.0.0.1','--port=3306','--user=root','--default-character-set=utf8mb4','--batch','--raw','--skip-column-names','--execute',$Sql)
    $lines = @(& $mysql @args)
    if ($LASTEXITCODE -ne 0) { throw "A metadata query failed for schema $SchemaName." }
    $value=($lines -join "`n")
    return $value.TrimEnd([char[]]"`r`n")
}
function Get-Records([string]$Sql) {
    $raw = Invoke-Query $Sql
    if ([string]::IsNullOrWhiteSpace($raw)) { return @() }
    return @($raw -split "`r?`n" | ForEach-Object { ,($_ -split "`t") })
}
function ConvertTo-MarkdownCell([string]$Value) { return (($Value -replace '\|','\|') -replace '[\r\n]+',' ') }
function ConvertTo-XmlText([string]$Value) { return [System.Security.SecurityElement]::Escape($Value) }

$descriptions = @{
    nguoi_dung='Danh tính và thông tin liên hệ dùng chung.'; tai_khoan='Thông tin đăng nhập, mật khẩu băm và trạng thái tài khoản.'
    vai_tro='Danh mục năm vai trò của hệ thống.'; tai_khoan_vai_tro='Gán một hoặc nhiều vai trò cho tài khoản.'
    password_reset='Mã và trạng thái yêu cầu đặt lại mật khẩu.'; hoc_vien='Hồ sơ học viên liên kết với người dùng.'
    nhan_vien='Hồ sơ nhân sự liên kết với người dùng.'; khoa_hoc='Danh mục khóa học, học phí và quy tắc đánh giá.'
    lop_hoc='Lớp học thuộc trực tiếp một khóa học.'; dang_ky_hoc='Đăng ký khóa học của học viên; lớp có thể được gán sau.'
    lich_hoc='Các buổi học và lịch phòng của từng lớp.'; phong_hoc='Phòng học và sức chứa.'
    diem_danh='Điểm danh học viên theo buổi học.'; lich_su_xep_lop='Lịch sử gán, đổi hoặc hủy xếp lớp.'
    hoa_don='Một hóa đơn cho một đăng ký, gồm học phí, giảm giá, đối trừ và số đã thanh toán.'
    don_thanh_toan='Lệnh thanh toán QR hoặc tiền mặt, trạng thái hết hạn và mã hiển thị.'
    giao_dich='Sổ ghi nhận các khoản tiền thực thu hoặc hoàn.'; bien_nhan_thanh_toan='Thông tin đối chiếu khoản chuyển tiền với hóa đơn.'
    hoan_tien='Yêu cầu và kết quả hoàn học phí đã được phê duyệt.'; sepay_su_kien='Sự kiện webhook SePay để chống xử lý trùng.'
    cash_handover='Bàn giao và xác nhận tiền mặt theo từng lệnh thanh toán.'
    ma_giam_gia='Mã giảm giá áp dụng chung cho mọi khóa học.'; luot_dung_ma='Sổ sử dụng mã giảm giá theo học viên và hóa đơn.'
    yeu_cau_hoc_vien='Yêu cầu hủy, bảo lưu, đổi lớp, học lại và hoàn tiền.'
    gia_tri_bao_luu='Giá trị học phí còn hiệu lực được bảo lưu.'; su_dung_bao_luu='Lịch sử đối trừ giá trị bảo lưu vào đăng ký mới.'
    cau_hinh_bao_luu='Quy định thời hạn và điều kiện bảo lưu.'; lich_thi='Lịch kỳ thi và giám thị được phân công.'
    diem_thi='Kết quả thi của học viên.'; chung_chi='Chứng chỉ hoàn thành và mã xác thực.'
    ket_qua_cuoi_khoa='Kết quả chốt cuối khóa, điểm và điều kiện hoàn thành.'
    thong_bao='Hộp thư thông báo dùng chung, theo người nhận và trạng thái đã đọc.'
    demo_member='Liên kết bản ghi demo với bộ dữ liệu demo để cách ly doanh thu.'
    demo_dataset='Bộ dữ liệu trình diễn tách khỏi dữ liệu thông thường.'
    demo_class_clock='Thời gian học mô phỏng riêng cho lớp demo.'
    demo_payment_audit='Nhật ký thanh toán mô phỏng.'; demo_email_outbox='Hàng đợi email demo.'
    completion_test_mode='Cấu hình bật/tắt chế độ hoàn thành lớp cho dữ liệu demo.'
    ma_nhan_vien_tu_tang='Bộ đếm cấp mã nhân viên dễ đọc, an toàn khi có giao dịch đồng thời.'
    ma_giam_gia_code_sequence='Bộ đếm tạo mã giảm giá.'; lop_hoc_code_sequence='Bộ đếm tạo mã lớp.'
    class_business_time='Mốc thời gian nghiệp vụ của lớp phục vụ chế độ trình diễn.'
    legacy_ca_thu_tien_archive='Bản lưu ca thu lịch sử chỉ được giữ khi có dòng hoặc liên kết có giá trị; ứng dụng mới không đọc hoặc ghi bảng này.'
    legacy_ma_ca_thu_tien_archive='Bản lưu mã ca thu lịch sử chỉ được giữ khi có dữ liệu cần bảo toàn; không thuộc luồng nghiệp vụ hiện hành.'
    legacy_noi_dung_lop_archive='Lịch sử tài liệu/bài tập trực tuyến cũ sau khi đã bỏ chức năng này.'
    legacy_bai_nop_archive='Lịch sử bài nộp trực tuyến cũ sau khi đã bỏ chức năng này.'
    legacy_coupon_scope_archive='Lịch sử phạm vi khóa học cũ của mã giảm giá trước khi chuyển sang áp dụng toàn khóa.'
    legacy_deferred_course_order_archive='Lịch sử hàng đợi khóa học tiên quyết đã bỏ khỏi đăng ký thông thường.'
    class_assessment='Cấu hình bài đánh giá theo lớp.'; class_assessment_score='Điểm bài đánh giá theo đăng ký.'
    course_mock_exam='Kỳ thi thử được cấu hình theo khóa học.'; grade_review='Yêu cầu rà soát điểm.'
    placement_audit='Nhật ký thao tác xếp lớp.'
}
$exactGroups = @{
    nguoi_dung='Tài khoản và phân quyền'; tai_khoan='Tài khoản và phân quyền'; vai_tro='Tài khoản và phân quyền'; tai_khoan_vai_tro='Tài khoản và phân quyền'; password_reset='Tài khoản và phân quyền'
    nhan_vien='Nhân sự'; ca_lam_viec='Nhân sự'; ca_lam_viec_hang_tuan='Nhân sự'; ma_nhan_vien_tu_tang='Bảng kỹ thuật cấp mã'
    hoc_vien='Đào tạo'; khoa_hoc='Đào tạo'; lop_hoc='Đào tạo'; dang_ky_hoc='Đào tạo'; lich_hoc='Đào tạo'; phong_hoc='Đào tạo'; diem_danh='Đào tạo'; lich_su_xep_lop='Đào tạo'; class_business_time='Demo và cách ly dữ liệu'
    lich_thi='Thi cử và chứng chỉ'; diem_thi='Thi cử và chứng chỉ'; chung_chi='Thi cử và chứng chỉ'; ket_qua_cuoi_khoa='Thi cử và chứng chỉ'; class_assessment='Thi cử và chứng chỉ'; class_assessment_score='Thi cử và chứng chỉ'; course_mock_exam='Thi cử và chứng chỉ'; grade_review='Thi cử và chứng chỉ'
    hoa_don='Tài chính'; don_thanh_toan='Tài chính'; giao_dich='Tài chính'; bien_nhan_thanh_toan='Tài chính'; hoan_tien='Tài chính'; sepay_su_kien='Tài chính'; cash_handover='Tài chính'; ma_giam_gia='Tài chính'; luot_dung_ma='Tài chính'
    yeu_cau_hoc_vien='Học vụ và bảo lưu'; gia_tri_bao_luu='Học vụ và bảo lưu'; su_dung_bao_luu='Học vụ và bảo lưu'; cau_hinh_bao_luu='Học vụ và bảo lưu'
    thong_bao='Thông báo';
}
function Get-Group([string]$Name) {
    if ($exactGroups.ContainsKey($Name)) { return $exactGroups[$Name] }
    if ($Name.StartsWith('legacy_')) { return 'Lưu trữ lịch sử' }
    if ($Name.StartsWith('demo_') -or $Name -in @('class_business_time','completion_test_mode')) { return 'Demo và cách ly dữ liệu' }
    if ($Name -match '(_sequence$|^ma_nhan_vien_tu_tang$)') { return 'Bảng kỹ thuật cấp mã' }
    if ($Name -match 'exam|diem|score|certificate|chung_chi|grade') { return 'Thi cử và chứng chỉ' }
    if ($Name -match 'retention|bao_luu|request|yeu_cau|placement') { return 'Học vụ và bảo lưu' }
    if ($Name -match 'invoice|hoa_don|payment|thanh_toan|giao_dich|refund|hoan_tien|coupon|giam_gia|sepay|cash|bien_nhan|quy') { return 'Tài chính' }
    return 'Đào tạo'
}
function Get-Description([string]$Name,[string]$Comment) {
    if ($descriptions.ContainsKey($Name)) { return $descriptions[$Name] }
    if (![string]::IsNullOrWhiteSpace($Comment)) { return $Comment }
    $plain = $Name -replace '^legacy_','lịch sử ' -replace '_',' '
    return "Bảng lưu thông tin $plain theo schema thực tế."
}

$tableSql = "SELECT TABLE_NAME,TABLE_TYPE,REPLACE(REPLACE(TABLE_COMMENT,CHAR(9),' '),CHAR(10),' ') FROM information_schema.TABLES WHERE TABLE_SCHEMA='$SchemaName' ORDER BY TABLE_TYPE,TABLE_NAME"
$tableRecords = Get-Records $tableSql
$sourceTableNames=@(Get-Records "SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA='$SourceSchemaName' AND TABLE_TYPE='BASE TABLE' ORDER BY TABLE_NAME" | ForEach-Object { $_[0] })
$sourceViewNames=@(Get-Records "SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA='$SourceSchemaName' AND TABLE_TYPE='VIEW' ORDER BY TABLE_NAME" | ForEach-Object { $_[0] })
$objects = @()
foreach ($row in $tableRecords) {
    $name=$row[0]; $type=$row[1]; $comment=$row[2]
    $quoted=$name.Replace('`','``')
    $count=[long](Invoke-Query "SELECT COUNT(*) FROM ``$SchemaName``.``$quoted``")
    $objects += [pscustomobject]@{Name=$name;Type=$type;Comment=$comment;Rows=$count;Group=(Get-Group $name);Description=(Get-Description $name $comment)}
}
$physical=@($objects | Where-Object Type -eq 'BASE TABLE')
$views=@($objects | Where-Object Type -eq 'VIEW')
$columnRows=Get-Records "SELECT TABLE_NAME,COLUMN_NAME,COLUMN_TYPE,IS_NULLABLE,COALESCE(COLUMN_DEFAULT,'∅'),EXTRA,COLUMN_KEY,REPLACE(REPLACE(COLUMN_COMMENT,CHAR(9),' '),CHAR(10),' '),ORDINAL_POSITION FROM information_schema.COLUMNS WHERE TABLE_SCHEMA='$SchemaName' ORDER BY TABLE_NAME,ORDINAL_POSITION"
$columns=@{}
foreach ($row in $columnRows) {
    $n=$row[0]
    if (!$columns.ContainsKey($n)) { $columns[$n]=@() }
    $columns[$n]+=[pscustomobject]@{Name=$row[1];Type=$row[2];Nullable=$row[3];Default=$row[4];Extra=$row[5];Key=$row[6];Comment=$row[7];Ordinal=[int]$row[8]}
}
$pkRows=Get-Records "SELECT TABLE_NAME,GROUP_CONCAT(COLUMN_NAME ORDER BY ORDINAL_POSITION SEPARATOR ',') FROM information_schema.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA='$SchemaName' AND CONSTRAINT_NAME='PRIMARY' GROUP BY TABLE_NAME"
$primary=@{}; foreach($row in $pkRows){$primary[$row[0]]=$row[1]}
$fkRows=Get-Records "SELECT TABLE_NAME,COLUMN_NAME,CONSTRAINT_NAME,REFERENCED_TABLE_NAME,REFERENCED_COLUMN_NAME,ORDINAL_POSITION FROM information_schema.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA='$SchemaName' AND REFERENCED_TABLE_NAME IS NOT NULL ORDER BY TABLE_NAME,CONSTRAINT_NAME,ORDINAL_POSITION"
$foreign=@{}; foreach($row in $fkRows){if(!$foreign.ContainsKey($row[0])){$foreign[$row[0]]=@()};$foreign[$row[0]]+=,[pscustomobject]@{Table=$row[0];Column=$row[1];Constraint=$row[2];RefTable=$row[3];RefColumn=$row[4];Ordinal=[int]$row[5]}}
$checkRows=Get-Records "SELECT tc.TABLE_NAME,tc.CONSTRAINT_NAME,REPLACE(REPLACE(cc.CHECK_CLAUSE,CHAR(9),' '),CHAR(10),' ') FROM information_schema.TABLE_CONSTRAINTS tc JOIN information_schema.CHECK_CONSTRAINTS cc ON cc.CONSTRAINT_SCHEMA=tc.CONSTRAINT_SCHEMA AND cc.CONSTRAINT_NAME=tc.CONSTRAINT_NAME WHERE tc.CONSTRAINT_SCHEMA='$SchemaName' AND tc.CONSTRAINT_TYPE='CHECK' ORDER BY tc.TABLE_NAME,tc.CONSTRAINT_NAME"
$checks=@{}; foreach($row in $checkRows){if(!$checks.ContainsKey($row[0])){$checks[$row[0]]=@()};$checks[$row[0]]+=,[pscustomobject]@{Name=$row[1];Clause=$row[2]}}
$indexRows=Get-Records "SELECT TABLE_NAME,INDEX_NAME,NON_UNIQUE,GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') FROM information_schema.STATISTICS WHERE TABLE_SCHEMA='$SchemaName' GROUP BY TABLE_NAME,INDEX_NAME,NON_UNIQUE ORDER BY TABLE_NAME,INDEX_NAME"
$indexes=@{}; foreach($row in $indexRows){if(!$indexes.ContainsKey($row[0])){$indexes[$row[0]]=@()};$indexes[$row[0]]+=,[pscustomobject]@{Name=$row[1];NonUnique=[int]$row[2];Columns=$row[3]}}

$sourceRoot='D:\my_code\english-center-1'
$migrationFiles=Get-ChildItem (Join-Path $sourceRoot 'database\migrations') -Filter '*.sql' | Where-Object { $_.BaseName -match '^\d{1,3}-' } | Sort-Object @{Expression={[int]([regex]::Match($_.BaseName,'^\d+').Value)}},Name
$migrationText=@{};foreach($file in $migrationFiles){$migrationText[$file.BaseName]=Get-Content -Raw $file.FullName}
$migrationAliases=@{dang_ky_hoc=@('dang_ky_hoc_phan');hoan_tien=@('hoan_tien_demo');thong_bao=@('app_notification','canh_bao_chuyen_can');don_thanh_toan=@('ma_don_hien_thi');hoa_don=@('chi_tiet_hoa_don');cash_handover=@('cash_handover_batch','cash_handover_batch_item','cash_handover_cashbook');ma_giam_gia=@('ma_giam_gia_khoa_hoc');lich_thi=@('giam_thi_ky_thi')}
$migrationByTable=@{}
$migrationDdlByTable=@{}
foreach($obj in $objects){
    $names=@($obj.Name);if($migrationAliases.ContainsKey($obj.Name)){$names+=@($migrationAliases[$obj.Name])}
    $migrationByTable[$obj.Name]=@($migrationFiles | Where-Object { $text=$migrationText[$_.BaseName]; $found=$false; foreach($n in $names){if($text -match ('(?<![A-Za-z0-9_])'+[regex]::Escape($n)+'(?![A-Za-z0-9_])')){$found=$true;break}}; $found } | ForEach-Object BaseName)
    $ddl=@()
    foreach($file in $migrationFiles){
        $text=$migrationText[$file.BaseName]
        foreach($n in $names){
            $q=[regex]::Escape($n)
            $actions=@()
            if($text -match ('(?is)\bCREATE\s+(?:TEMPORARY\s+)?TABLE\s+(?:IF\s+NOT\s+EXISTS\s+)?`?'+$q+'`?(?=[\s(;])')){$actions+='CREATE TABLE'}
            if($text -match ('(?is)\bCREATE\s+(?:OR\s+REPLACE\s+)?VIEW\s+`?'+$q+'`?(?=[\s(;])')){$actions+='CREATE/REPLACE VIEW'}
            if($text -match ('(?is)\bALTER\s+TABLE\s+(?:IF\s+EXISTS\s+)?`?'+$q+'`?(?=[\s(;])')){$actions+='ALTER TABLE'}
            if($text -match ('(?is)\bRENAME\s+TABLE\b[^;]*`?'+$q+'`?(?=[\s,;])')){$actions+='RENAME TABLE'}
            if($text -match ('(?is)\bDROP\s+(?:TABLE|VIEW)\s+(?:IF\s+EXISTS\s+)?`?'+$q+'`?(?=[\s(;])')){$actions+='DROP TABLE/VIEW'}
            if($actions.Count){$ddl+=('{0} ({1})' -f $file.BaseName,(($actions | Select-Object -Unique) -join ', '));break}
        }
    }
    $migrationDdlByTable[$obj.Name]=$ddl
}
$javaFiles=Get-ChildItem (Join-Path $sourceRoot 'src\main\java') -Recurse -Filter '*.java'
$usedFiles=@{}
foreach($obj in $objects){
    $pattern='(?<![A-Za-z0-9_])'+[regex]::Escape($obj.Name)+'(?![A-Za-z0-9_])'
    $hits=@($javaFiles | Where-Object {
        $sourceText=Get-Content -Raw -LiteralPath $_.FullName
        if($null -eq $sourceText){$sourceText=''}
        [regex]::IsMatch($sourceText,$pattern)
    })
    $usedFiles[$obj.Name]=($hits | ForEach-Object { $_.FullName.Substring($sourceRoot.Length+1) })
}

$finalTableNames=@($physical | ForEach-Object Name)
$retainedNames=@($sourceTableNames | Where-Object { $finalTableNames -contains $_ })
$droppedNames=@($sourceTableNames | Where-Object { $finalTableNames -notcontains $_ })
$addedNames=@($finalTableNames | Where-Object { $sourceTableNames -notcontains $_ })
$cashShiftSourceRows=[long](Invoke-Query "SELECT (SELECT COUNT(*) FROM ``$SourceSchemaName``.ca_thu_tien)+(SELECT COUNT(*) FROM ``$SourceSchemaName``.ma_ca_thu_tien)")
$cashShiftSourceLinks=[long](Invoke-Query "SELECT (SELECT COUNT(*) FROM ``$SourceSchemaName``.bien_nhan_thanh_toan WHERE refund_shift_id IS NOT NULL)+(SELECT COUNT(*) FROM ``$SourceSchemaName``.giao_dich WHERE shift_id IS NOT NULL)+(SELECT COUNT(*) FROM ``$SourceSchemaName``.hoan_tien_demo WHERE shift_id IS NOT NULL)")
$cashShiftLineage=if($physical.Name -contains 'legacy_ca_thu_tien_archive' -or $physical.Name -contains 'legacy_ma_ca_thu_tien_archive'){
    "ca_thu_tien + ma_ca_thu_tien → legacy archives (source rows=$cashShiftSourceRows; referenced rows=$cashShiftSourceLinks; retained because historical data/links require preservation)"
}else{
    "ca_thu_tien + ma_ca_thu_tien → removed with incoming FKs and the three unused nullable link columns (source rows=$cashShiftSourceRows; referenced rows=$cashShiftSourceLinks; empty unused storage)"
}
$legacyNames=@($physical | Where-Object { $_.Name.StartsWith('legacy_') } | ForEach-Object Name)
$demoNames=@($physical | Where-Object { $_.Name -match '^(demo_|class_business_time$|completion_test_mode$)' } | ForEach-Object Name)
$technicalNames=@($physical | Where-Object { $_.Name -match '(_sequence$|^ma_nhan_vien_tu_tang$)' } | ForEach-Object Name)
$specialNames=@($legacyNames+$demoNames+$technicalNames | Sort-Object -Unique)
$operationalNames=@($physical | Where-Object { $specialNames -notcontains $_.Name } | ForEach-Object Name)
$metadata=[ordered]@{Schema=$SchemaName;SourceSchema=$SourceSchemaName;GeneratedAt=(Get-Date).ToString('yyyy-MM-dd HH:mm:ss zzz');SourcePhysicalTables=$sourceTableNames.Count;SourceViews=$sourceViewNames.Count;PhysicalTables=$physical.Count;Views=$views.Count;OperationalTableNames=$operationalNames;LegacyArchiveTableNames=$legacyNames;DemoTableNames=$demoNames;TechnicalSequenceTableNames=$technicalNames;RetainedTableNames=$retainedNames;DroppedTableNames=$droppedNames;AddedTableNames=$addedNames;Objects=$objects;Columns=$columns;PrimaryKeys=$primary;ForeignKeys=$foreign;UniqueAndOtherIndexes=$indexes;Checks=$checks;MigrationMentions=$migrationByTable;MigrationDdl=$migrationDdlByTable;BackendSourceMentions=$usedFiles}
$metadata | ConvertTo-Json -Depth 12 | Set-Content -Encoding UTF8 (Join-Path $OutputDirectory 'schema-metadata.json')

$dict=New-Object System.Collections.Generic.List[string]
$dict.Add('# Từ điển dữ liệu Red English (schema sau M57)')
$dict.Add('')
$dict.Add("Schema: ``$SchemaName`` · $($physical.Count) bảng vật lý · $($views.Count) VIEW · tạo lúc $((Get-Date).ToString('yyyy-MM-dd HH:mm:ss zzz'))")
$dict.Add('Số dòng là COUNT(*) trực tiếp trên từng đối tượng trong schema đã migrate. Backend usage được dò tĩnh trong Java; nó thể hiện tham chiếu mã nguồn, không thay thế kiểm thử runtime.')
$dict.Add('')
foreach($obj in ($objects | Sort-Object Group,Name)){
    $dict.Add("## ``$($obj.Name)``")
    $dict.Add('')
    $dict.Add("- Nhóm: $($obj.Group). Loại: $($obj.Type). Dòng: $($obj.Rows).")
    $dict.Add("- Chức năng: $(ConvertTo-MarkdownCell $obj.Description)")
    $pk=if($primary.ContainsKey($obj.Name)){$primary[$obj.Name]}else{'—'}
    $dict.Add("- Khóa chính: ``$pk``.")
    $fks=@($foreign[$obj.Name] | ForEach-Object { "``$($_.Constraint)``: ``$($_.Column)`` → ``$($_.RefTable).$($_.RefColumn)``" })
    $dict.Add("- Khóa ngoại: $(if($fks.Count){$fks -join '; '}else{'không có'}).")
    $idx=@($indexes[$obj.Name] | ForEach-Object { if($_.NonUnique -eq 0){"UNIQUE ``$($_.Name)``(``$($_.Columns)``)"}else{"INDEX ``$($_.Name)``(``$($_.Columns)``)"} })
    $dict.Add("- Index: $(if($idx.Count){$idx -join '; '}else{'không có'}).")
    $mig=@($migrationByTable[$obj.Name]);$dict.Add("- Tệp migration có tham chiếu tên bảng: $(if($mig.Count){$mig -join ', '}else{'không tìm thấy'}).")
    $ddl=@($migrationDdlByTable[$obj.Name]);$dict.Add("- DDL tĩnh nhận diện được: $(if($ddl.Count){$ddl -join ', '}else{'không dò thấy CREATE/ALTER/RENAME/DROP theo tên; có thể được tạo từ SQL cài đặt ban đầu hoặc SQL động'}).")
    if($usedFiles.ContainsKey($obj.Name) -and $usedFiles[$obj.Name].Count){$dict.Add("- Backend: có tham chiếu tĩnh tại $($usedFiles[$obj.Name] -join ', ').")}
    else{$dict.Add('- Backend: không thấy tham chiếu tĩnh trong Java đang chạy; kiểm tra thêm SQL động/migration trước khi kết luận không dùng.')}
    if($checks.ContainsKey($obj.Name)){$dict.Add("- CHECK: $(($checks[$obj.Name] | ForEach-Object { "$($_.Name): $($_.Clause)" }) -join '; ')")}
    $dict.Add('')
    $dict.Add('| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |')
    $dict.Add('|---|---|---:|---|---|---|---|')
    foreach($col in $columns[$obj.Name]){$dict.Add("| ``$($col.Name)`` | ``$($col.Type)`` | $($col.Nullable) | ``$(ConvertTo-MarkdownCell $col.Default)`` | $($col.Key) | $(ConvertTo-MarkdownCell $col.Extra) | $(ConvertTo-MarkdownCell $col.Comment) |")}
    $dict.Add('')
}
Set-Content -Encoding UTF8 -Path (Join-Path $OutputDirectory 'data-dictionary.md') -Value $dict

$groups=[ordered]@{
  overview=@('khoa_hoc','lop_hoc','hoc_vien','dang_ky_hoc','hoa_don','don_thanh_toan','giao_dich','lich_hoc','diem_danh','lich_thi','diem_thi','chung_chi','yeu_cau_hoc_vien','gia_tri_bao_luu')
  core22=@('nguoi_dung','tai_khoan','vai_tro','tai_khoan_vai_tro','hoc_vien','nhan_vien','khoa_hoc','lop_hoc','dang_ky_hoc','lich_hoc','diem_danh','hoa_don','don_thanh_toan','giao_dich','hoan_tien','yeu_cau_hoc_vien','gia_tri_bao_luu','su_dung_bao_luu','lich_thi','diem_thi','ket_qua_cuoi_khoa','chung_chi')
  accounts=@('nguoi_dung','tai_khoan','vai_tro','tai_khoan_vai_tro','password_reset','hoc_vien','nhan_vien')
  training=@('khoa_hoc','lop_hoc','hoc_vien','dang_ky_hoc','lich_hoc','phong_hoc','diem_danh','lich_su_xep_lop')
  staff=@('nhan_vien','ca_lam_viec','ca_lam_viec_hang_tuan','ma_nhan_vien_tu_tang','nguoi_dung','tai_khoan')
  exams=@('lop_hoc','dang_ky_hoc','lich_thi','diem_thi','ket_qua_cuoi_khoa','chung_chi','nhan_vien')
  finance=@('hoc_vien','dang_ky_hoc','hoa_don','don_thanh_toan','giao_dich','bien_nhan_thanh_toan','hoan_tien','cash_handover','sepay_su_kien','ma_giam_gia','luot_dung_ma')
  retention=@('hoc_vien','khoa_hoc','lop_hoc','dang_ky_hoc','hoa_don','yeu_cau_hoc_vien','gia_tri_bao_luu','su_dung_bao_luu','cau_hinh_bao_luu','hoan_tien')
  demo_technical=@('demo_dataset','demo_member','demo_class_clock','demo_payment_audit','demo_email_outbox','class_business_time','legacy_noi_dung_lop_archive','legacy_bai_nop_archive','legacy_coupon_scope_archive','legacy_deferred_course_order_archive','legacy_ca_thu_tien_archive','legacy_ma_ca_thu_tien_archive')
}
$core22Members=@($groups.core22 | Where-Object { $physical.Name -contains $_ })
if($core22Members.Count -ne 22){throw "The live schema does not contain the exact 22 core entities expected for the report ERD; found $($core22Members.Count)."}
$core22Doc=New-Object System.Collections.Generic.List[string]
$core22Doc.Add('# 22 thực thể lõi Red English')
$core22Doc.Add('')
$core22Doc.Add("Sơ đồ được chọn từ các bảng vật lý thực tế của ``$SchemaName`` sau M57. Đây là lát cắt nghiệp vụ chính, không thay thế từ điển dữ liệu đầy đủ hay các ERD chuyên đề. Phòng học, biên nhận chuyển khoản chưa khớp, cấu hình, hộp thư và bảng kỹ thuật được mô tả trong từ điển/ERD chuyên đề riêng; không được coi là đã bị xóa khỏi schema.")
$core22Doc.Add('')
$core22Doc.Add('| STT | Thực thể | Nhóm | Chức năng | Thuộc tính thực tế | PK | FK |')
$core22Doc.Add('|---:|---|---|---|---|---|---|')
for($i=0;$i -lt $core22Members.Count;$i++){
    $name=$core22Members[$i]
    $obj=$physical | Where-Object Name -eq $name | Select-Object -First 1
    $attrs=@($columns[$name] | ForEach-Object { "``$($_.Name)``: ``$($_.Type)``" }) -join ', '
    $pk=if($primary.ContainsKey($name)){$primary[$name]}else{'—'}
    $fks=@($foreign[$name] | ForEach-Object { "``$($_.Column)`` → ``$($_.RefTable).$($_.RefColumn)``" }) -join '; '
    $core22Doc.Add("| $($i+1) | ``$name`` | $($obj.Group) | $(ConvertTo-MarkdownCell $obj.Description) | $attrs | ``$pk`` | $(if($fks){$fks}else{'—'}) |")
}
Set-Content -Encoding UTF8 (Join-Path $OutputDirectory 'core-entities-22.md') $core22Doc
$foreignByTarget=@{};foreach($row in $fkRows){if(!$foreignByTarget.ContainsKey($row[3])){$foreignByTarget[$row[3]]=@()};$foreignByTarget[$row[3]]+=,[pscustomobject]@{Child=$row[0];Column=$row[1];Constraint=$row[2];Target=$row[3];TargetColumn=$row[4]}}
foreach($entry in $groups.GetEnumerator()){
    $members=@($entry.Value | Where-Object { $physical.Name -contains $_ } | Sort-Object -Unique)
    if(!$members.Count){continue}
    $memberSet=@{};foreach($n in $members){$memberSet[$n]=$true}
    $edges=@($fkRows | Where-Object { $memberSet.ContainsKey($_[0]) -and $memberSet.ContainsKey($_[3]) } | ForEach-Object { [pscustomobject]@{Child=$_[0];ChildColumn=$_[1];Parent=$_[3];ParentColumn=$_[4]} })
    $mmd=New-Object System.Collections.Generic.List[string]
    $mmd.Add('erDiagram')
    foreach($n in $members){$mmd.Add("  $n {");$keyCols=@();if($primary.ContainsKey($n)){$keyCols+=@($primary[$n].Split(','))};if($foreign.ContainsKey($n)){$keyCols+=@($foreign[$n] | ForEach-Object Column)};foreach($cn in ($keyCols | Sort-Object -Unique)){$col=@($columns[$n] | Where-Object Name -eq $cn | Select-Object -First 1);if($col.Count){$mmd.Add("    $($col[0].Type -replace '[^A-Za-z0-9_].*$','') $cn $(if($primary.ContainsKey($n) -and $primary[$n].Split(',') -contains $cn){'PK'}else{'FK'})")}};$mmd.Add('  }')}
    foreach($e in $edges){$mmd.Add("  $($e.Parent) ||--o{ $($e.Child) : `"$($e.ChildColumn)`"")}
    $mmdPath=Join-Path $OutputDirectory ("erd-{0}.mmd" -f $entry.Key)
    Set-Content -Encoding UTF8 -Path $mmdPath -Value $mmd

    $cols=if($members.Count -gt 18){4}elseif($members.Count -gt 10){3}else{2}
    $boxW=300;$boxH=104;$gapX=58;$gapY=45;$rows=[math]::Ceiling($members.Count/$cols)
    $width=50+$cols*($boxW+$gapX);$height=90+$rows*($boxH+$gapY)
    $positions=@{}
    for($i=0;$i -lt $members.Count;$i++){$colIndex=$i%$cols;$rowIndex=[math]::Floor($i/$cols);$positions[$members[$i]]=[pscustomobject]@{X=35+$colIndex*($boxW+$gapX);Y=45+$rowIndex*($boxH+$gapY)}}
    $svg=New-Object System.Collections.Generic.List[string]
    $svg.Add("<svg xmlns='http://www.w3.org/2000/svg' width='$width' height='$height' viewBox='0 0 $width $height'>")
    $svg.Add("<rect width='100%' height='100%' fill='#fff8f8'/><text x='28' y='28' font-family='Segoe UI' font-size='20' font-weight='700' fill='#7f1730'>Red English · $($entry.Key)</text>")
    foreach($e in $edges){$p=$positions[$e.Parent];$c=$positions[$e.Child];$x1=$p.X+$boxW/2;$y1=$p.Y+$boxH/2;$x2=$c.X+$boxW/2;$y2=$c.Y+$boxH/2;$svg.Add("<line x1='$x1' y1='$y1' x2='$x2' y2='$y2' stroke='#b93b51' stroke-width='1.4' opacity='.68'/>")}
    foreach($n in $members){$p=$positions[$n];$svg.Add("<rect x='$($p.X)' y='$($p.Y)' width='$boxW' height='$boxH' rx='8' fill='#fff' stroke='#a72840' stroke-width='1.5'/><rect x='$($p.X)' y='$($p.Y)' width='$boxW' height='29' rx='8' fill='#f7dfe3'/><text x='$($p.X+12)' y='$($p.Y+20)' font-family='Segoe UI' font-size='14' font-weight='700' fill='#74182e'>$(ConvertTo-XmlText $n)</text>")
        $keys=New-Object System.Collections.Generic.List[string];if($primary.ContainsKey($n)){$keys.Add('PK '+$primary[$n])};if($foreign.ContainsKey($n)){foreach($fk in $foreign[$n]){$keys.Add('FK '+$fk.Column+' → '+$fk.RefTable)}}
        $shown=@($keys | Select-Object -First 4);$line=0;foreach($label in $shown){$line++;$clean=$label;if($clean.Length -gt 39){$clean=$clean.Substring(0,36)+'…'};$svg.Add("<text x='$($p.X+12)' y='$($p.Y+49+($line-1)*15)' font-family='Segoe UI' font-size='10' fill='#263746'>$(ConvertTo-XmlText $clean)</text>")}
    }
    $svg.Add('</svg>');$svgPath=Join-Path $OutputDirectory ("erd-{0}.svg" -f $entry.Key);Set-Content -Encoding UTF8 -Path $svgPath -Value $svg
    try {
      Add-Type -AssemblyName System.Drawing
      $bmp=New-Object System.Drawing.Bitmap ([int]($width*2)),([int]($height*2));$g=[System.Drawing.Graphics]::FromImage($bmp);$g.ScaleTransform(2,2);$g.Clear([System.Drawing.Color]::FromArgb(255,248,248));$font=New-Object System.Drawing.Font('Segoe UI',10);$titleFont=New-Object System.Drawing.Font('Segoe UI',10,[System.Drawing.FontStyle]::Bold);$edgePen=New-Object System.Drawing.Pen([System.Drawing.Color]::FromArgb(170,185,59,81),1);$borderPen=New-Object System.Drawing.Pen([System.Drawing.Color]::FromArgb(167,40,64),1.2);$dark=[System.Drawing.Brushes]::DarkSlateGray;$red=[System.Drawing.Brushes]::Maroon;$fill=[System.Drawing.Brushes]::White
      $g.DrawString("Red English · $($entry.Key)",$titleFont,$red,28,8)
      foreach($e in $edges){$p=$positions[$e.Parent];$c=$positions[$e.Child];$g.DrawLine($edgePen,[single]($p.X+$boxW/2),[single]($p.Y+$boxH/2),[single]($c.X+$boxW/2),[single]($c.Y+$boxH/2))}
      foreach($n in $members){$p=$positions[$n];$rect=New-Object System.Drawing.RectangleF([single]$p.X,[single]$p.Y,[single]$boxW,[single]$boxH);$g.FillRectangle($fill,$rect);$g.DrawRectangle($borderPen,[single]$p.X,[single]$p.Y,[single]$boxW,[single]$boxH);$g.DrawString($n,$titleFont,$red,[single]($p.X+9),[single]($p.Y+7));$keys=New-Object System.Collections.Generic.List[string];if($primary.ContainsKey($n)){$keys.Add('PK '+$primary[$n])};if($foreign.ContainsKey($n)){foreach($fk in $foreign[$n]){$keys.Add('FK '+$fk.Column+' -> '+$fk.RefTable)}};$shown=@($keys|Select-Object -First 4);$line=0;foreach($label in $shown){$line++;if($label.Length -gt 40){$label=$label.Substring(0,37)+'...'};$g.DrawString($label,$font,$dark,[single]($p.X+9),[single]($p.Y+32+($line-1)*15))}}
      $pngPath=Join-Path $OutputDirectory ("erd-{0}.png" -f $entry.Key);$bmp.Save($pngPath,[System.Drawing.Imaging.ImageFormat]::Png);$g.Dispose();$bmp.Dispose();$font.Dispose();$titleFont.Dispose();$edgePen.Dispose();$borderPen.Dispose()
    } catch { Write-Warning "Could not render PNG for ERD $($entry.Key): $($_.Exception.Message)" }
}

$lineage=@(
  @('dang_ky_hoc_phan','dang_ky_hoc','Đổi tên, giữ toàn bộ hồ sơ đăng ký'),
  @('chi_tiet_hoa_don','hoa_don','Gộp một-một; giữ ID dòng cũ và số tiền/giảm giá/đối trừ trên hóa đơn'),
  @('hoan_tien_demo','hoan_tien','Đổi tên, giữ dữ liệu và liên kết'),
  @('giam_thi_ky_thi','lich_thi.invigilator_id','Gộp giám thị duy nhất; migration dừng nếu một kỳ có nhiều giám thị/conflict'),
  @('cash_handover_batch + cash_handover_batch_item + cash_handover_cashbook','cash_handover','Gộp dữ liệu theo từng lệnh; giữ ID lô/sổ quỹ tham chiếu và khoản thực nhận; không đoán số cũ không được ghi'),
  @('ma_don_hien_thi','don_thanh_toan.display_number','Gộp bộ đếm mã hóa đơn hiển thị vào lệnh thanh toán'),
  @('ma_giam_gia_khoa_hoc','legacy_coupon_scope_archive','Lưu lịch sử phạm vi; mã hiện tại áp dụng toàn khóa'),
  @('thong_bao + app_notification','thong_bao','Hợp nhất hộp thư theo người dùng, giữ trạng thái đọc và thời điểm'),
  @('canh_bao_chuyen_can','thong_bao','Chuyển lịch sử nhắc thành thông báo; cảnh báo mới tính từ điểm danh'),
  @('noi_dung_lop + bai_nop','Chỉ tạo legacy archive nếu có dữ liệu','Bỏ API và tính năng nội dung/bài nộp; không tạo bảng archive rỗng'),
  @('hoc_phan','lop_hoc.course_id + class offering attributes','Chuyển tên, thứ tự, học phí, thời lượng và trạng thái sang lớp đang tham chiếu; bỏ FK và bảng học phần, không tạo archive'),
  @('deferred_course_order','Chỉ tạo legacy archive nếu có dữ liệu','Bỏ điều kiện tiên quyết khỏi đăng ký; không tạo bảng archive rỗng'),
  @('ca_thu_tien + ma_ca_thu_tien','—',$cashShiftLineage)
)
$mergeOperations=@(
  'Hóa đơn và chi tiết hóa đơn → 1 nhóm';
  'Giám thị của kỳ thi → cột trên kỳ thi';
  'Bàn giao theo lô và sổ quỹ → bàn giao theo lệnh';
  'Mã đơn hiển thị → cột trên lệnh thanh toán';
  'Hộp thư cũ và cảnh báo chuyên cần → hộp thư chung'
)
$crosswalk=New-Object System.Collections.Generic.List[string];$crosswalk.Add('# Đối chiếu schema trước và sau tinh gọn');$crosswalk.Add('');$crosswalk.Add("Nguồn: ``$SourceSchemaName`` sau M56; đích: ``$SchemaName`` sau M57. Tên đối tượng và số lượng được truy vấn trực tiếp từ MySQL.");$crosswalk.Add('');$crosswalk.Add('| Trước | Sau | Cách xử lý |');$crosswalk.Add('|---|---|---|');foreach($x in $lineage){$crosswalk.Add("| ``$($x[0])`` | ``$($x[1])`` | $($x[2]) |")};$crosswalk.Add('');$crosswalk.Add('## Số lượng theo tên bảng');$crosswalk.Add('');$crosswalk.Add("- Trước M57: $($sourceTableNames.Count) bảng vật lý, $($sourceViewNames.Count) VIEW.");$crosswalk.Add("- Sau M57: $($physical.Count) bảng vật lý, $($views.Count) VIEW.");$crosswalk.Add("- Còn nguyên tên: $($retainedNames.Count); tên nguồn không còn: $($droppedNames.Count); tên mới: $($addedNames.Count).");$crosswalk.Add("- Tên nguồn không còn: ``$(($droppedNames | Sort-Object) -join '`, `')``.");$crosswalk.Add("- Tên mới: ``$(($addedNames | Sort-Object) -join '`, `')``.");$crosswalk.Add("- Nhóm thao tác gộp nghiệp vụ được mô tả ở trên: $($mergeOperations.Count); số bảng vật lý ròng chỉ được xác định bằng số BASE TABLE đã truy vấn trước/sau.");$crosswalk.Add('- Đổi tên bảng hoặc chuyển bảng sang `legacy_*` không tự giảm số bảng vật lý.');$crosswalk.Add('- Bảng `legacy_*` là vùng lưu lịch sử đã gỡ khỏi luồng nghiệp vụ; không tính là bảng đang hoạt động.');$crosswalk.Add('- Bảng demo/sequence được giữ khi còn phục vụ cách ly demo hoặc cấp mã đồng thời.');Set-Content -Encoding UTF8 (Join-Path $OutputDirectory 'schema-before-after.md') $crosswalk

$relations=New-Object System.Collections.Generic.List[string];$relations.Add('# Mô hình quan hệ — khóa ngoại thực tế');$relations.Add('');$relations.Add('| Bảng con | Cột | Constraint | Bảng cha | Cột cha |');$relations.Add('|---|---|---|---|---|');foreach($r in $fkRows){$relations.Add("| ``$($r[0])`` | ``$($r[1])`` | ``$($r[2])`` | ``$($r[3])`` | ``$($r[4])`` |")};Set-Content -Encoding UTF8 (Join-Path $OutputDirectory 'relationships.md') $relations

$classDoc=New-Object System.Collections.Generic.List[string]
$classDoc.Add('# Phân loại bảng vật lý sau M57')
$classDoc.Add('')
$classDoc.Add("Thống kê truy vấn trực tiếp từ schema ``$SchemaName``. Đổi tên một bảng không làm giảm số bảng vật lý; chỉ so sánh tổng số BASE TABLE trước/sau mới cho biết mức giảm ròng.")
$classDoc.Add('')
$classDoc.Add("- Bảng nghiệp vụ đang hoạt động: $($operationalNames.Count).")
$classDoc.Add("- Bảng lưu trữ lịch sử ``legacy_*``: $($legacyNames.Count).")
$classDoc.Add("- Bảng demo/thời gian mô phỏng: $($demoNames.Count).")
$classDoc.Add("- Bảng kỹ thuật cấp mã: $($technicalNames.Count).")
$classDoc.Add("- VIEW: $($views.Count).")
$classDoc.Add('')
$classDoc.Add('| Phân loại | Tên bảng | Số dòng | Backend Java có tham chiếu tĩnh |')
$classDoc.Add('|---|---|---:|---|')
foreach($obj in $physical){
    $category=if($legacyNames -contains $obj.Name){'Lưu trữ lịch sử'}elseif($demoNames -contains $obj.Name){'Demo/thời gian mô phỏng'}elseif($technicalNames -contains $obj.Name){'Kỹ thuật'}else{'Nghiệp vụ đang hoạt động'}
    $backend=if($usedFiles[$obj.Name].Count){$usedFiles[$obj.Name] -join ', '}else{'Không thấy trong Java'}
    $classDoc.Add("| $category | ``$($obj.Name)`` | $($obj.Rows) | $(ConvertTo-MarkdownCell $backend) |")
}
Set-Content -Encoding UTF8 (Join-Path $OutputDirectory 'physical-table-classification.md') $classDoc

$installer=Join-Path $OutputDirectory 'english-center-refactored.sql'
& $dump --protocol=TCP --host=127.0.0.1 --port=3306 --user=root --no-data --routines --triggers --events --hex-blob --set-gtid-purged=OFF --no-tablespaces "--result-file=$installer" $SchemaName
if($LASTEXITCODE -ne 0 -or !(Test-Path -LiteralPath $installer)){throw 'Could not export the actual post-M57 schema installer.'}
$ddl=Get-Content -Raw $installer
$ddl=[regex]::Replace($ddl,'DEFINER=`[^`]+`@`[^`]+`\s*','')
$ddl=[regex]::Replace($ddl,'(?m)^USE\s+`[^`]+`;?\s*$','')
$ddl += "`n-- Minimal non-secret bootstrap rows for a clean empty database.`nINSERT IGNORE INTO vai_tro(id,name,description) VALUES ('ADMIN','Administrator',NULL),('TRAINING_STAFF','Training staff',NULL),('ACCOUNTANT','Accountant',NULL),('TEACHER','Teacher',NULL),('STUDENT','Student',NULL);`nINSERT IGNORE INTO cau_hinh_bao_luu(id,max_elapsed_percent,validity_months,max_holds_per_enrollment) VALUES (1,50,6,1);`n"
[System.IO.File]::WriteAllText($installer,$ddl,[System.Text.UTF8Encoding]::new($false))

$readme=@'
# Tài liệu schema sau tái cấu trúc

Các tài liệu trong thư mục này được sinh từ `information_schema` và `COUNT(*)` của schema local đã chạy migration 57. Chúng chỉ được xem là tài liệu chính thức nếu file metadata ghi đúng schema clone QA và migration 57 hoàn tất.

- `data-dictionary.md`: chức năng, dòng dữ liệu, cột, kiểu, PK/FK, CHECK và dấu vết tham chiếu Java.
- `core-entities-22.md` và `erd-core22.*`: lát cắt 22 thực thể nghiệp vụ thực tế cho báo cáo; bảng phụ trợ vẫn có trong từ điển và ERD chuyên đề.
- `physical-table-classification.md`: phân biệt bảng hoạt động, lưu trữ, demo và kỹ thuật; số lượng là số BASE TABLE thực.
- `relationships.md`: toàn bộ FK thực tế.
- `schema-before-after.md`: các phép đổi tên, gộp và lưu trữ lịch sử.
- `erd-*.mmd`: sơ đồ Mermaid có thể sửa.
- `erd-*.svg` và `erd-*.png`: bản xuất để chèn báo cáo.
- `english-center-refactored.sql`: DDL từ schema đã chạy, không chứa bản ghi sản xuất; chỉ thêm 5 role và cấu hình bảo lưu mặc định, không chứa tài khoản/mật khẩu.

Không dùng dump cài mới để thay thế backup. M57 là migration nâng cấp; chạy trên bản sao backup và kiểm tra xong trước khi xem xét bất cứ triển khai production nào.
'@
Set-Content -Encoding UTF8 (Join-Path $OutputDirectory 'README.md') $readme
Write-Host "Schema docs generated from ${SchemaName}: $($physical.Count) base tables, $($views.Count) views. Output: $OutputDirectory"
