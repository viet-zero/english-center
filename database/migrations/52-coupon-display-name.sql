ALTER TABLE ma_giam_gia ADD COLUMN name VARCHAR(100) NULL AFTER code;

UPDATE ma_giam_gia
SET name=CONCAT('Ưu đãi ',code)
WHERE name IS NULL OR TRIM(name)='';

ALTER TABLE ma_giam_gia MODIFY COLUMN name VARCHAR(100) NOT NULL;
