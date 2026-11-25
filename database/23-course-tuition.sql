ALTER TABLE khoa_hoc ADD COLUMN tuition DECIMAL(15,2) NULL CHECK (tuition >= 0);

-- Một học phần đang mở có giá rõ ràng. Khóa nhiều học phần cần xác nhận giá mới.
UPDATE khoa_hoc k JOIN (
    SELECT course_id, MAX(tuition) AS tuition
    FROM hoc_phan WHERE status='ACTIVE' GROUP BY course_id HAVING COUNT(*)=1
) price ON price.course_id=k.id
SET k.tuition=price.tuition;

