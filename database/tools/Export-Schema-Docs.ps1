param(
    [Parameter(Mandatory=$true)][ValidatePattern('^[A-Za-z0-9_]+$')][string]$SchemaName,
    [ValidateRange(1025,65535)][int]$Port=3306,
    [string]$OutputDirectory=(Join-Path (Split-Path $PSScriptRoot -Parent) 'docs\current')
)
$ErrorActionPreference='Stop'
$mysql='C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe'
$previousPassword=[Environment]::GetEnvironmentVariable('MYSQL_PWD','Process')
try {
    if ([string]::IsNullOrEmpty($env:MYSQL_PWD)) {
        $secure=Read-Host 'Local MySQL password (hidden; do not paste into chat)' -AsSecureString
        if (!$secure.Length) {throw 'Local MySQL authentication is required.'}
        $pointer=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
        try {$env:MYSQL_PWD=[Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer)}
        finally {[Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer);$secure.Dispose()}
    }
    $client=@('--protocol=TCP','--host=127.0.0.1',"--port=$Port",'--user=root','--default-character-set=utf8mb4','--batch','--raw','--skip-column-names')
    function Query([string]$Sql) {
        $lines=@(& $mysql @client --execute=$Sql)
        if($LASTEXITCODE -ne 0){throw 'Read-only local schema export failed.'}
        return $lines
    }
    New-Item -ItemType Directory -Path $OutputDirectory -Force | Out-Null
    $columns=@(Query "SELECT TABLE_NAME,COLUMN_NAME,COLUMN_TYPE,IS_NULLABLE,COALESCE(COLUMN_DEFAULT,'NULL'),EXTRA,COLUMN_KEY FROM information_schema.columns WHERE table_schema='$SchemaName' ORDER BY TABLE_NAME,ORDINAL_POSITION" | ForEach-Object {
        $c=$_ -split "`t";[pscustomobject]@{Table=$c[0];Column=$c[1];Type=$c[2];Nullable=$c[3];Default=$c[4];Extra=$c[5];Key=$c[6]}
    })
    $foreign=@(Query "SELECT TABLE_NAME,COLUMN_NAME,CONSTRAINT_NAME,REFERENCED_TABLE_NAME,REFERENCED_COLUMN_NAME FROM information_schema.key_column_usage WHERE constraint_schema='$SchemaName' AND referenced_table_name IS NOT NULL ORDER BY TABLE_NAME,CONSTRAINT_NAME,ORDINAL_POSITION" | ForEach-Object {
        $c=$_ -split "`t";[pscustomobject]@{Table=$c[0];Column=$c[1];Constraint=$c[2];Parent=$c[3];ParentColumn=$c[4]}
    })
    $indexes=@(Query "SELECT TABLE_NAME,INDEX_NAME,NON_UNIQUE,GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX) FROM information_schema.statistics WHERE table_schema='$SchemaName' GROUP BY TABLE_NAME,INDEX_NAME,NON_UNIQUE ORDER BY TABLE_NAME,INDEX_NAME" | ForEach-Object {
        $c=$_ -split "`t";[pscustomobject]@{Table=$c[0];Index=$c[1];NonUnique=$c[2];Columns=$c[3]}
    })
    $checks=@(Query "SELECT t.TABLE_NAME,t.CONSTRAINT_NAME,c.CHECK_CLAUSE FROM information_schema.table_constraints t JOIN information_schema.check_constraints c ON c.CONSTRAINT_SCHEMA=t.CONSTRAINT_SCHEMA AND c.CONSTRAINT_NAME=t.CONSTRAINT_NAME WHERE t.CONSTRAINT_SCHEMA='$SchemaName' AND t.CONSTRAINT_TYPE='CHECK' ORDER BY t.TABLE_NAME,t.CONSTRAINT_NAME" | ForEach-Object {
        $c=$_ -split "`t";[pscustomobject]@{Table=$c[0];Constraint=$c[1];Clause=$c[2]}
    })
    $tables=@(Query "SELECT TABLE_NAME,TABLE_TYPE FROM information_schema.tables WHERE table_schema='$SchemaName' ORDER BY TABLE_NAME" | ForEach-Object {
        $c=$_ -split "`t";$name=$c[0];$type=$c[1]
        if($name -notmatch '^[A-Za-z0-9_]+$'){throw 'Unsupported table name.'}
        $rows=[long](Query "SELECT COUNT(*) FROM ``$SchemaName``.``$name``")
        [pscustomobject]@{Table=$name;ObjectType=$type;Columns=@($columns | Where-Object Table -eq $name).Count;Rows=$rows}
    })
    $csvOptions=@{Encoding='UTF8'}
    if($PSVersionTable.PSVersion.Major -le 5){$csvOptions.NoTypeInformation=$true}
    $columns | Export-Csv -LiteralPath (Join-Path $OutputDirectory 'columns.csv') @csvOptions
    $foreign | Export-Csv -LiteralPath (Join-Path $OutputDirectory 'foreign-keys.csv') @csvOptions
    $indexes | Export-Csv -LiteralPath (Join-Path $OutputDirectory 'indexes.csv') @csvOptions
    $checks | Export-Csv -LiteralPath (Join-Path $OutputDirectory 'checks.csv') @csvOptions
    $tables | Export-Csv -LiteralPath (Join-Path $OutputDirectory 'objects.csv') @csvOptions
    $meta=[ordered]@{Schema=$SchemaName;GeneratedAt=(Get-Date).ToString('o');Source='Read-only local MySQL metadata and COUNT(*)';PhysicalTables=@($tables | Where-Object ObjectType -eq 'BASE TABLE').Count;Views=@($tables | Where-Object ObjectType -eq 'VIEW').Count;ForeignKeys=@($foreign.Constraint | Sort-Object -Unique).Count;ProductionVerified=$false}
    $meta | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $OutputDirectory 'metadata.json') -Encoding UTF8
    $lines=New-Object 'System.Collections.Generic.List[string]'
    $lines.Add('# Schema local hiện tại');$lines.Add('');$lines.Add("Nguồn: $SchemaName. $($meta.PhysicalTables) bảng, $($meta.Views) VIEW. Không phải kiểm kê production.")
    foreach($t in $tables){
        $lines.Add('');$lines.Add("## $($t.Table)");$lines.Add('');$lines.Add("$($t.ObjectType); $($t.Columns) cột; $($t.Rows) dòng.");$lines.Add('')
        $lines.Add('| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |');$lines.Add('|---|---|---|---|---|---|')
        foreach($c in @($columns | Where-Object Table -eq $t.Table)){
            $fk=@($foreign | Where-Object {$_.Table -eq $c.Table -and $_.Column -eq $c.Column} | ForEach-Object {"$($_.Parent).$($_.ParentColumn)"}) -join ', '
            $lines.Add("| $($c.Column) | $($c.Type) | $($c.Nullable) | $($c.Default) | $($c.Key) | $fk |")
        }
    }
    $lines | Set-Content -LiteralPath (Join-Path $OutputDirectory 'data-dictionary.md') -Encoding UTF8
    Write-Host "Schema documentation: $($meta.PhysicalTables) tables, $($meta.Views) views; $OutputDirectory"
} finally {[Environment]::SetEnvironmentVariable('MYSQL_PWD',$previousPassword,'Process')}
