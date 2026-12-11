CREATE TABLE IF NOT EXISTS ma_giam_gia_code_sequence (
    sequence_id TINYINT UNSIGNED NOT NULL PRIMARY KEY,
    last_code_number BIGINT UNSIGNED NOT NULL
) ENGINE=InnoDB;

INSERT IGNORE INTO ma_giam_gia_code_sequence(sequence_id,last_code_number)
SELECT 1,COALESCE(MAX(CAST(SUBSTRING(code,4) AS UNSIGNED)),0)
FROM ma_giam_gia
WHERE code REGEXP '^GD_[0-9]+$';
