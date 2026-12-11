-- Expand limits without converting or rewriting historical entrance scores.
SET @ddl=IF(EXISTS(SELECT 1 FROM information_schema.TABLE_CONSTRAINTS WHERE CONSTRAINT_SCHEMA=DATABASE() AND TABLE_NAME='khoa_hoc' AND CONSTRAINT_NAME='khoa_hoc_chk_4'),'ALTER TABLE khoa_hoc DROP CHECK khoa_hoc_chk_4','SELECT 1');
PREPARE q FROM @ddl; EXECUTE q; DEALLOCATE PREPARE q;
ALTER TABLE khoa_hoc MODIFY entry_score DECIMAL(5,2) NULL;
SET @ddl=IF(EXISTS(SELECT 1 FROM information_schema.TABLE_CONSTRAINTS WHERE CONSTRAINT_SCHEMA=DATABASE() AND TABLE_NAME='khoa_hoc' AND CONSTRAINT_NAME='chk_course_entry_range'),'SELECT 1','ALTER TABLE khoa_hoc ADD CONSTRAINT chk_course_entry_range CHECK (entry_score IS NULL OR entry_score BETWEEN 0 AND 990)');
PREPARE q FROM @ddl; EXECUTE q; DEALLOCATE PREPARE q;
SET @ddl=IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='hoc_vien' AND COLUMN_NAME='entrance_grading_model'),'SELECT 1',"ALTER TABLE hoc_vien ADD entrance_grading_model VARCHAR(12) NOT NULL DEFAULT 'GENERAL_10'");
PREPARE q FROM @ddl; EXECUTE q; DEALLOCATE PREPARE q;
