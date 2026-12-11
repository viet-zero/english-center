-- Run once after migration 41. Existing classes keep their prior rules.
ALTER TABLE lop_hoc DROP CHECK lop_hoc_chk_4,
 ADD grading_model VARCHAR(12) NOT NULL DEFAULT 'LEGACY',
 MODIFY completion_pass_score DECIMAL(5,2) NOT NULL DEFAULT 5,
 ADD CHECK ((grading_model IN ('LEGACY','GENERAL_10') AND completion_pass_score BETWEEN 0 AND 10)
 OR (grading_model='IELTS' AND completion_pass_score BETWEEN 0 AND 9 AND MOD(completion_pass_score*2,1)=0)
 OR (grading_model='TOEIC_LR' AND completion_pass_score BETWEEN 10 AND 990 AND MOD(completion_pass_score,5)=0));
ALTER TABLE lich_thi ADD exam_kind ENUM('MIDTERM','FINAL','QUIZ','LEGACY_MOCK') NULL;
UPDATE lich_thi SET exam_kind=CASE
 WHEN LOWER(TRIM(title)) COLLATE utf8mb4_0900_ai_ci REGEXP '^(thi thử|kiểm tra thử|mock)([^[:alnum:]]|$)' THEN 'LEGACY_MOCK'
 WHEN LOWER(TRIM(title)) COLLATE utf8mb4_0900_ai_ci REGEXP '^(thi cuối khóa|kiểm tra cuối khóa|cuối kỳ|final)([^[:alnum:]]|$)' THEN 'FINAL' END;
ALTER TABLE diem_thi DROP CHECK diem_thi_chk_1, MODIFY score DECIMAL(5,2) NOT NULL,
 ADD CHECK(score BETWEEN 0 AND 990),
 ADD listening DECIMAL(5,2), ADD reading_score DECIMAL(5,2), ADD writing DECIMAL(3,1), ADD speaking DECIMAL(3,1);
ALTER TABLE ket_qua_cuoi_khoa MODIFY final_score DECIMAL(5,2) NOT NULL, MODIFY pass_score DECIMAL(5,2) NOT NULL;
ALTER TABLE chung_chi ADD grading_model VARCHAR(12) NOT NULL DEFAULT 'LEGACY', MODIFY final_score DECIMAL(5,2) NOT NULL;
-- Review unclassified legacy exams; do not infer their types from scores.
SELECT class_id,id,title FROM lich_thi WHERE exam_kind IS NULL;
