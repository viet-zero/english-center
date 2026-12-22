param(
    [ValidateRange(1025,65535)][int]$Port = 33419,
    [switch]$SkipBackendTests
)
$ErrorActionPreference = 'Stop'
$project = Split-Path (Split-Path $PSScriptRoot -Parent) -Parent
$installer = Join-Path $project 'database\english-center.sql'
$mysqlHome = 'C:\Program Files\MySQL\MySQL Server 8.0'
$mysql = Join-Path $mysqlHome 'bin\mysql.exe'
$mysqld = Join-Path $mysqlHome 'bin\mysqld.exe'
$mysqladmin = Join-Path $mysqlHome 'bin\mysqladmin.exe'
foreach ($file in @($installer,$mysql,$mysqld,$mysqladmin)) {
    if (!(Test-Path -LiteralPath $file)) { throw "Required local file/tool is missing: $file" }
}
if (Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction SilentlyContinue) {
    throw "Local port $Port is already in use. Select another local QA port."
}
$run = 'red-english-installer-' + [guid]::NewGuid().ToString('N')
$temporaryRoot = [IO.Path]::GetFullPath([IO.Path]::GetTempPath())
$work = Join-Path $temporaryRoot $run
$data = Join-Path $work 'data'
$results = Join-Path $project 'target\installer-qa'
New-Item -ItemType Directory -Path $data,$results -Force | Out-Null
$saved = @{}
$names = @('MYSQL_PWD','LOCAL_QA_MYSQL_PASSWORD','SPRING_DATASOURCE_URL','SPRING_DATASOURCE_USERNAME','SPRING_DATASOURCE_PASSWORD','BREVO_API_KEY','BREVO_SENDER_EMAIL','JAVA_HOME','PATH')
foreach ($name in $names) { $saved[$name] = [Environment]::GetEnvironmentVariable($name,'Process') }
$password = [guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')
$server = $null
$schema = 'red_english_installqa_' + [guid]::NewGuid().ToString('N')
$client = @('--protocol=TCP','--host=127.0.0.1',"--port=$Port",'--user=root','--default-character-set=utf8mb4','--batch','--raw','--skip-column-names','--connect-timeout=3')
function Read-LocalSql([string]$Query) {
    $value = & $mysql @client --execute=$Query
    if ($LASTEXITCODE -ne 0) { throw 'Isolated local MySQL command failed. No existing server was selected.' }
    return ($value -join "`n").Trim()
}
try {
    $init = Start-Process -FilePath $mysqld -ArgumentList @('--no-defaults','--initialize-insecure',('--basedir="{0}"' -f $mysqlHome),("--datadir=$data"),("--log-error=$work\initialize.log")) -WindowStyle Hidden -PassThru -Wait
    if ($init.ExitCode -ne 0) { throw "Could not initialize the isolated MySQL data directory. Review $work\initialize.log" }
    $server = Start-Process -FilePath $mysqld -ArgumentList @('--no-defaults',('--basedir="{0}"' -f $mysqlHome),("--datadir=$data"),("--port=$Port"),'--bind-address=127.0.0.1','--mysqlx=OFF','--skip-log-bin','--performance-schema=OFF','--innodb-buffer-pool-size=134217728','--max-connections=40',("--log-error=$work\server.log")) -WindowStyle Hidden -PassThru
    $env:MYSQL_PWD = ''
    $ready = $false
    for ($attempt=0; $attempt -lt 60; $attempt++) {
        if ($server.HasExited) { throw "Isolated MySQL stopped. Review $work\server.log" }
        $savedErrorAction=$ErrorActionPreference
        $ErrorActionPreference='Continue'
        & $mysqladmin --protocol=TCP --host=127.0.0.1 "--port=$Port" --user=root --connect-timeout=1 ping 2>$null | Out-Null
        $pingExit=$LASTEXITCODE
        $ErrorActionPreference=$savedErrorAction
        if ($pingExit -eq 0) { $ready=$true; break }
        Start-Sleep -Seconds 1
    }
    if (!$ready) { throw 'Isolated MySQL did not become ready.' }
    # Send the ephemeral password through stdin, not the command line or logs.
    "ALTER USER 'root'@'localhost' IDENTIFIED BY '$password';" | & $mysql @client
    if ($LASTEXITCODE -ne 0) { throw 'Could not secure the isolated MySQL account.' }
    $env:MYSQL_PWD = $password
    $null = Read-LocalSql "CREATE DATABASE $schema CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"
    $empty = Read-LocalSql "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='$schema';"
    if ($empty -ne '0') { throw 'The installer target must be empty.' }
    $OutputEncoding = [Text.UTF8Encoding]::new($false)
    [IO.File]::ReadAllText($installer,[Text.Encoding]::UTF8) | & $mysql @client "--database=$schema" | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'Single-file import failed against the new isolated schema.' }
    $tables = Read-LocalSql "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='$schema' AND table_type='BASE TABLE';"
    $views = Read-LocalSql "SELECT COUNT(*) FROM information_schema.views WHERE table_schema='$schema';"
    if ($tables -ne '41' -or $views -ne '5') { throw "Object count differs: $tables tables, $views views." }
    $roles = Read-LocalSql "SELECT COUNT(*) FROM $schema.vai_tro;"
    if ($roles -ne '5') { throw 'The five roles were not initialized.' }
    foreach ($view in @('class_business_time','report_bien_nhan','report_giao_dich','report_hoan_tien','report_sepay')) {
        $null = Read-LocalSql "SELECT COUNT(*) FROM $schema.$view;"
    }
    # A course fixture is test input, never a row in the public installer.
    $null = Read-LocalSql "INSERT INTO $schema.khoa_hoc(id,name,tuition,duration_hours,pass_score) VALUES('installer-qa-course','Installer QA course',100000,24,5);"
    $env:LOCAL_QA_MYSQL_PASSWORD = $password
    $env:SPRING_DATASOURCE_URL = "jdbc:mysql://127.0.0.1:$Port/${schema}?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Ho_Chi_Minh"
    $env:SPRING_DATASOURCE_USERNAME = 'root'
    $env:SPRING_DATASOURCE_PASSWORD = $password
    $env:BREVO_API_KEY = ''
    $env:BREVO_SENDER_EMAIL = ''
    $report = [ordered]@{Installer='database/english-center.sql';SHA256=(Get-FileHash -LiteralPath $installer -Algorithm SHA256).Hash;Tables=[int]$tables;Views=[int]$views;Roles=[int]$roles;ViewQueries='5/5 passed';MySqlEndpoint="127.0.0.1:$Port";Backend='Not run';ProductionChanged=$false}
    if (!$SkipBackendTests) {
        $candidates=@($env:JAVA_HOME)
        $candidates+=@(Get-ChildItem 'C:\Program Files\Java','C:\Program Files\Eclipse Adoptium' -Directory -ErrorAction SilentlyContinue | Sort-Object Name -Descending | ForEach-Object FullName)
        $selectedJdk=$null
        foreach ($candidate in $candidates) {
            if (!$candidate) { continue }
            $compiler=Join-Path $candidate 'bin\javac.exe'
            if (!(Test-Path -LiteralPath $compiler)) { continue }
            $version=(& $compiler -version 2>&1 | Out-String)
            if ($version -match 'javac (\d+)' -and [int]$Matches[1] -ge 21) { $selectedJdk=$candidate; break }
        }
        if (!$selectedJdk) { throw 'JDK 21 or newer is required for backend verification.' }
        $env:JAVA_HOME=$selectedJdk
        $env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
        Push-Location -LiteralPath $project
        try {
            & (Join-Path $project 'mvnw.cmd') verify "-Didentity.test.port=$Port" "-Dcash.test.port=$Port" "-Droom.test.port=$Port" 2>&1 | Tee-Object -FilePath (Join-Path $results 'backend.log')
            if ($LASTEXITCODE -ne 0) { throw 'Backend verification failed; inspect target/surefire-reports and target/installer-qa/backend.log.' }
            $total=0; $failures=0; $errors=0; $skipped=0
            foreach ($f in Get-ChildItem (Join-Path $project 'target\surefire-reports') -Filter 'TEST-*.xml') {
                [xml]$x=Get-Content -Raw -LiteralPath $f.FullName
                $total += [int]$x.testsuite.tests; $failures += [int]$x.testsuite.failures
                $errors += [int]$x.testsuite.errors; $skipped += [int]$x.testsuite.skipped
            }
            if ($failures -or $errors) { throw 'Surefire contains failed tests.' }
            $report.Backend=@{Tests=$total;Failures=$failures;Errors=$errors;Skipped=$skipped;Note='Removed-feature tests are replaced by normal-operation regression tests.'}
        } finally { Pop-Location }
    }
    & (Join-Path $PSScriptRoot 'Export-Schema-Docs.ps1') -SchemaName $schema -Port $Port -OutputDirectory (Join-Path $project 'database\docs\current')
    $report | ConvertTo-Json -Depth 5 | Set-Content -Encoding UTF8 -LiteralPath (Join-Path $results 'result.json')
    Write-Host "PASS single installer: $tables tables, $views views, five roles; all five VIEW queries passed."
    Write-Host "QA report: $results\result.json"
} finally {
    if ($server -and !$server.HasExited) {
        & $mysqladmin --protocol=TCP --host=127.0.0.1 "--port=$Port" --user=root --connect-timeout=3 shutdown 2>$null | Out-Null
        if (!$server.WaitForExit(15000)) { Stop-Process -Id $server.Id -Force }
    }
    foreach ($name in $names) { [Environment]::SetEnvironmentVariable($name,$saved[$name],'Process') }
    # Only this invocation's newly-created datadir can be removed.
    $resolved = [IO.Path]::GetFullPath($work)
    $allowed = [IO.Path]::GetFullPath((Join-Path $temporaryRoot $run))
    if ($resolved -eq $allowed -and $resolved.StartsWith($temporaryRoot,[StringComparison]::OrdinalIgnoreCase) -and $run -match '^red-english-installer-[a-f0-9]{32}$') {
        foreach ($log in @('initialize.log','server.log')) {
            $file=Join-Path $work $log
            if (Test-Path -LiteralPath $file) { Copy-Item -LiteralPath $file -Destination (Join-Path $results $log) -Force }
        }
        Remove-Item -LiteralPath $resolved -Recurse -Force
    }
    $password=$null
}
