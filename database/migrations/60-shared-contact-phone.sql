-- Phone is contact data; only tai_khoan.username identifies a login.
-- Remove only single-column UNIQUE indexes on phone. No stored values change.
-- Keep a nonunique lookup index. Safe to run again.
SET @drop_phone_unique = (
  SELECT GROUP_CONCAT(CONCAT('DROP INDEX `', REPLACE(index_name, '`', '``'), '`') SEPARATOR ', ')
  FROM (
    SELECT index_name
    FROM information_schema.statistics
    WHERE table_schema=DATABASE() AND table_name='nguoi_dung'
      AND non_unique=0 AND index_name <> 'PRIMARY'
    GROUP BY index_name
    HAVING COUNT(*)=1 AND MAX(column_name)='phone'
  ) AS phone_unique_indexes
);
SET @phone_ddl = IF(@drop_phone_unique IS NULL, 'SELECT 1',
  CONCAT('ALTER TABLE nguoi_dung ', @drop_phone_unique));
PREPARE phone_statement FROM @phone_ddl;
EXECUTE phone_statement;
DEALLOCATE PREPARE phone_statement;

SET @phone_lookup_exists = (
  SELECT COUNT(*) FROM information_schema.statistics
  WHERE table_schema=DATABASE() AND table_name='nguoi_dung'
    AND non_unique=1 AND seq_in_index=1 AND column_name='phone'
);
SET @phone_ddl = IF(@phone_lookup_exists > 0, 'SELECT 1',
  'ALTER TABLE nguoi_dung ADD INDEX idx_nguoi_dung_phone_contact (phone)');
PREPARE phone_statement FROM @phone_ddl;
EXECUTE phone_statement;
DEALLOCATE PREPARE phone_statement;
