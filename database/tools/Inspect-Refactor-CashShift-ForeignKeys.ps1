param([string]$SchemaName='red_english_refactor_20261211180939770')

$ErrorActionPreference='Stop'
if($SchemaName -notmatch '^[A-Za-z0-9_]+$'){throw 'SchemaName contains unsupported characters.'}
$mysql='C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe'
if(!(Test-Path -LiteralPath $mysql)){throw 'Local MySQL client was not found.'}
$secure=Read-Host 'Enter local MySQL root password (hidden; do not paste it into chat)' -AsSecureString
if($secure.Length -eq 0){throw 'Local MySQL authentication is required.'}
$ptr=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
try{$password=[Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr)}
finally{[Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr);$secure.Dispose()}

$oldPassword=[Environment]::GetEnvironmentVariable('MYSQL_PWD','Process')
try{
    $env:MYSQL_PWD=$password
    $query=@"
SELECT TABLE_NAME,CONSTRAINT_NAME,
       GROUP_CONCAT(CONCAT(COLUMN_NAME,' -> ',REFERENCED_TABLE_NAME,'.',REFERENCED_COLUMN_NAME)
                    ORDER BY ORDINAL_POSITION SEPARATOR ', ')
FROM information_schema.KEY_COLUMN_USAGE
WHERE CONSTRAINT_SCHEMA='$SchemaName'
  AND REFERENCED_TABLE_SCHEMA='$SchemaName'
  AND REFERENCED_TABLE_NAME IN ('ca_thu_tien','ma_ca_thu_tien')
  AND TABLE_NAME NOT IN ('ca_thu_tien','ma_ca_thu_tien')
GROUP BY TABLE_NAME,CONSTRAINT_NAME
ORDER BY TABLE_NAME,CONSTRAINT_NAME;
"@
    $rows=@(& $mysql --protocol=TCP --host=127.0.0.1 --port=3306 --user=root --default-character-set=utf8mb4 --batch --raw --skip-column-names --execute $query)
    if($LASTEXITCODE -ne 0){throw "Read-only FK inspection failed for local schema $SchemaName."}
    if(!$rows.Count){Write-Host "No external cash-shift foreign keys found in $SchemaName."}
    else{
        Write-Host "External foreign keys in isolated schema $SchemaName (child table | constraint | child columns -> referenced columns):"
        $rows | ForEach-Object { Write-Host $_ }
    }
    Write-Host 'This inspection is read-only; it did not alter the schema.'
}
finally{
    [Environment]::SetEnvironmentVariable('MYSQL_PWD',$oldPassword,'Process')
    Remove-Variable password,ptr -ErrorAction SilentlyContinue
}
