param([Parameter(Mandatory)][int]$MySqlPort)

$ErrorActionPreference = 'Stop'
$projectDir = Split-Path $PSScriptRoot -Parent
$logDir = Join-Path $env:TEMP 'english-center-exam'
$mysql = (Get-Command mysql.exe -ErrorAction SilentlyContinue).Source
if (!$mysql) {
    $mysql = Get-ChildItem 'C:\Program Files\MySQL\*\bin\mysql.exe' -File |
        Select-Object -First 1 -ExpandProperty FullName
}
if (!$mysql) { throw 'MySQL client not found.' }

$mysqlArgs = @('--protocol=TCP','--host=127.0.0.1',"--port=$MySqlPort",'--user=root','--default-character-set=utf8mb4')
$env:MYSQL_PWD = $env:DB_PASSWORD
try {
    $exists = & $mysql @mysqlArgs --batch --skip-column-names --execute="SELECT COUNT(*) FROM information_schema.SCHEMATA WHERE SCHEMA_NAME='english_center_exam'"
    if ($LASTEXITCODE -ne 0) { throw 'Could not connect to MySQL.' }
    if ($exists -eq '1') {
        $ready = & $mysql @mysqlArgs english_center_exam --batch --skip-column-names --execute='SELECT id FROM exam_demo_ready WHERE id=1'
        if ($LASTEXITCODE -ne 0 -or $ready -ne '1') { throw 'Exam database setup is incomplete. Check the exam initialization logs.' }
        return
    }

    & $mysql @mysqlArgs --execute='CREATE DATABASE english_center_exam CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci'
    if ($LASTEXITCODE -ne 0) { throw 'Could not create the exam database.' }
    $databaseDir = Join-Path $projectDir 'database'
    $schema = Join-Path $databaseDir 'english-center.sql'
    $process = Start-Process -FilePath $mysql -ArgumentList ($mysqlArgs + 'english_center_exam') -RedirectStandardInput $schema -RedirectStandardOutput "$logDir\mysql.out.log" -RedirectStandardError "$logDir\mysql.err.log" -WindowStyle Hidden -Wait -PassThru
    if ($process.ExitCode -ne 0) { throw 'Could not import english-center.sql. See the exam logs.' }

    $examSeed = @'
-- LOCAL DEMO ONLY: all seeded users use the password 123456.
-- Never use this password or hash in a deployed/non-demo database.
SET @demo_password_hash = '$2a$10$vwhJuMdbeYYw/acop5k.MO68JY8e/UPZsU35lsw4WBpRYpjyNH0fG';
INSERT INTO nguoi_dung (id, full_name, phone) VALUES
 ('demo-user-student','Đặng Minh Việt','000000004'), ('demo-user-racer','Trần Khánh Vy','000000006'),
 ('demo-user-teacher','Giảng viên Demo','000000005'), ('demo-user-accountant','Kế toán Demo','000000003'),
 ('demo-user-admin','Quản trị viên Demo','000000001'), ('demo-user-training','Nhân viên đào tạo Demo','000000002');
INSERT INTO nguoi_dung (id,full_name,phone) VALUES
 ('demo-user-admin-test','Admin kiem thu','000000000');
INSERT INTO tai_khoan (id,user_id,username,password_hash) VALUES
 ('demo-acc-student','demo-user-student','demo.student',@demo_password_hash),
 ('demo-acc-racer','demo-user-racer','demo.student2',@demo_password_hash),
 ('demo-acc-teacher','demo-user-teacher','demo.teacher',@demo_password_hash),
 ('demo-acc-accountant','demo-user-accountant','demo.accountant',@demo_password_hash),
 ('demo-acc-admin','demo-user-admin','demo.admin',@demo_password_hash),
 ('demo-acc-training','demo-user-training','demo.training',@demo_password_hash),
 ('demo-acc-admin-test','demo-user-admin-test','000000000',@demo_password_hash);
INSERT INTO tai_khoan_vai_tro (account_id,role_id) VALUES
 ('demo-acc-student','STUDENT'),('demo-acc-racer','STUDENT'),('demo-acc-teacher','TEACHER'),
 ('demo-acc-accountant','ACCOUNTANT'),('demo-acc-admin','ADMIN'),
 ('demo-acc-training','TRAINING_STAFF'),('demo-acc-admin-test','ADMIN');
INSERT INTO hoc_vien (id,user_id,student_code) VALUES
 ('demo-student','demo-user-student','DEMO-HV01'),('demo-racer','demo-user-racer','DEMO-HV02');
INSERT INTO nhan_vien (id,user_id,employee_code) VALUES
 ('demo-teacher','demo-user-teacher','DEMO-GV01'),('demo-accountant','demo-user-accountant','DEMO-KT01'),
 ('demo-admin','demo-user-admin','DEMO-AD01'),('demo-training','demo-user-training','DEMO-DT01'),
 ('demo-admin-test','demo-user-admin-test','DEMO-AD02');
INSERT INTO hoc_phan (id,course_id,name,sequence_number,tuition,duration_hours)
 VALUES ('demo-module','demo-course','Giao tiep can ban',1,1000000.00,24);
INSERT INTO lop_hoc (id,module_id,teacher_id,class_code,start_date,end_date,max_students) VALUES
 ('demo-class','demo-module','demo-teacher','DEMO-GT01',CURRENT_DATE + INTERVAL 7 DAY,CURRENT_DATE + INTERVAL 35 DAY,12),
 ('demo-last-seat','demo-module','demo-teacher','DEMO-GT02',CURRENT_DATE + INTERVAL 8 DAY,CURRENT_DATE + INTERVAL 36 DAY,1);
INSERT INTO phong_hoc (id,name,capacity) VALUES ('demo-room','Phong 101',15);
INSERT INTO lich_hoc (id,class_id,room_id,lesson_date,start_time,end_time) VALUES
 ('demo-lesson','demo-class','demo-room',CURRENT_DATE + INTERVAL 7 DAY,'18:00','20:00'),
 ('demo-lesson-race','demo-last-seat','demo-room',CURRENT_DATE + INTERVAL 8 DAY,'18:00','20:00');
'@
    $OutputEncoding = [Text.UTF8Encoding]::new($false)
    $examSeed | & $mysql @mysqlArgs english_center_exam
    if ($LASTEXITCODE -ne 0) { throw 'Could not load exam fixtures.' }

    & $mysql @mysqlArgs english_center_exam --execute="UPDATE khoa_hoc SET tuition=2000 WHERE id='demo-course'; CREATE TABLE exam_demo_ready (id INT PRIMARY KEY); INSERT INTO exam_demo_ready VALUES (1);"
    if ($LASTEXITCODE -ne 0) { throw 'Could not complete the exam database setup.' }
} finally {
    Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
}
