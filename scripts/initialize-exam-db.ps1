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
    $files = @(Get-Item (Join-Path $databaseDir 'schema.sql')) +
        @(Get-ChildItem $databaseDir -File -Filter '*.sql' | Where-Object Name -match '^\d\d-' | Sort-Object Name) +
        @(Get-Item (Join-Path $databaseDir 'demo-seed.sql'))
    foreach ($file in $files) {
        $process = Start-Process -FilePath $mysql -ArgumentList ($mysqlArgs + 'english_center_exam') `
            -RedirectStandardInput $file.FullName -RedirectStandardOutput "$logDir\mysql.out.log" `
            -RedirectStandardError "$logDir\mysql.err.log" -WindowStyle Hidden -Wait -PassThru
        if ($process.ExitCode -ne 0) { throw "Could not import $($file.Name). See $logDir\mysql.err.log." }
    }
    & $mysql @mysqlArgs english_center_exam --execute="UPDATE khoa_hoc SET tuition=2000 WHERE id='demo-course'; CREATE TABLE exam_demo_ready (id INT PRIMARY KEY); INSERT INTO exam_demo_ready VALUES (1);"
    if ($LASTEXITCODE -ne 0) { throw 'Could not complete the exam database setup.' }
} finally {
    Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
}
