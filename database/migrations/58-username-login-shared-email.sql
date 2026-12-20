-- Login identifies tai_khoan.username; contact email may belong to several people.
-- Existing usernames, account IDs, email values and passwords are preserved.
-- Run against the selected application schema. Safe to run more than once.
SET @drop_email_unique = (
  SELECT GROUP_CONCAT(CONCAT('DROP INDEX `', REPLACE(index_name, '`', '``'), '`') SEPARATOR ', ')
  FROM (
    SELECT index_name
    FROM information_schema.statistics
    WHERE table_schema=DATABASE() AND table_name='nguoi_dung'
      AND non_unique=0 AND index_name <> 'PRIMARY'
    GROUP BY index_name
    HAVING COUNT(*)=1 AND MAX(column_name)='email'
  ) AS email_unique_indexes
);
SET @email_ddl = IF(@drop_email_unique IS NULL, 'SELECT 1',
  CONCAT('ALTER TABLE nguoi_dung ', @drop_email_unique));
PREPARE email_statement FROM @email_ddl;
EXECUTE email_statement;
DEALLOCATE PREPARE email_statement;

SET @email_lookup_exists = (
  SELECT COUNT(*) FROM information_schema.statistics
  WHERE table_schema=DATABASE() AND table_name='nguoi_dung'
    AND non_unique=1 AND seq_in_index=1 AND column_name='email'
);
SET @email_ddl = IF(@email_lookup_exists > 0, 'SELECT 1',
  'ALTER TABLE nguoi_dung ADD INDEX idx_nguoi_dung_email_contact (email)');
PREPARE email_statement FROM @email_ddl;
EXECUTE email_statement;
DEALLOCATE PREPARE email_statement;
