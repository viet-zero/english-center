-- Repair known literal question-mark replacements in exam titles.
SET NAMES utf8mb4;
UPDATE lich_thi SET title = REPLACE(REPLACE(REPLACE(title,
  'Gi?a k?', 'Giữa kỳ'), 'Cu?i k?', 'Cuối kỳ'), 'Demo ch?ng ch?', 'Demo chứng chỉ')
WHERE title LIKE '%Gi?a k?%' OR title LIKE '%Cu?i k?%' OR title LIKE '%Demo ch?ng ch?%';
