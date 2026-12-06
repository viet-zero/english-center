-- Chạy một lần trên english_center_demo đã áp dụng migration 06–20.
-- Dữ liệu cố định để tái hiện tình huống tại ngày 2026-11-21.
USE english_center_demo;
START TRANSACTION;

INSERT INTO vai_tro (id,name)
SELECT 'TEACHER','Teacher' WHERE NOT EXISTS (SELECT 1 FROM vai_tro WHERE id='TEACHER');
INSERT INTO vai_tro (id,name)
SELECT 'STUDENT','Student' WHERE NOT EXISTS (SELECT 1 FROM vai_tro WHERE id='STUDENT');
INSERT INTO vai_tro (id,name)
SELECT 'ADMIN','Administrator' WHERE NOT EXISTS (SELECT 1 FROM vai_tro WHERE id='ADMIN');
INSERT INTO vai_tro (id,name)
SELECT 'ACCOUNTANT','Accountant' WHERE NOT EXISTS (SELECT 1 FROM vai_tro WHERE id='ACCOUNTANT');
INSERT INTO vai_tro (id,name)
SELECT 'TRAINING_STAFF','Training staff' WHERE NOT EXISTS (SELECT 1 FROM vai_tro WHERE id='TRAINING_STAFF');

-- Mật khẩu local của các tài khoản kịch bản: 123456.
SET @scenario_hash = '$2a$10$vwhJuMdbeYYw/acop5k.MO68JY8e/UPZsU35lsw4WBpRYpjyNH0fG';
INSERT INTO nguoi_dung (id,full_name) VALUES
('sc-admin','Quản lý mẫu'),('sc-training','Đào tạo mẫu'),('sc-cashier','Kế toán mẫu'),
('sc-gv1','Nguyễn Hà Anh'),('sc-gv2','Trần Hải Yến'),('sc-gv3','Phạm Minh Tâm'),
('sc-gv4','Lê Thanh Mai'),('sc-gv5','Vũ Anh Thư'),
('sc-nam','Lê Hoàng Nam'),('sc-lan','Phạm Thị Lan'),('sc-quan','Đỗ Minh Quân'),
('sc-trang','Ngô Thu Trang'),('sc-tuan','Bùi Anh Tuấn'),('sc-linh','Vũ Khánh Linh'),
('sc-bao','Trần Gia Bảo'),('sc-duyen','Hoàng Mỹ Duyên'),('sc-huy','Phan Đức Huy'),
('sc-ngoc','Nguyễn Bảo Ngọc'),('sc-an','Nguyễn Minh An');
UPDATE nguoi_dung SET phone=CASE id
    WHEN 'sc-training' THEN '000000012' WHEN 'sc-cashier' THEN '000000013' WHEN 'sc-quan' THEN '000000014'
END WHERE id IN ('sc-training','sc-cashier','sc-quan');
INSERT INTO tai_khoan (id,user_id,username,password_hash)
SELECT CONCAT(id,'-acc'),id,CONCAT('mau.',SUBSTRING(id,4)),@scenario_hash
FROM nguoi_dung WHERE id IN ('sc-admin','sc-training','sc-cashier','sc-gv1','sc-gv2','sc-gv3','sc-gv4','sc-gv5',
    'sc-nam','sc-lan','sc-quan','sc-trang','sc-tuan','sc-linh','sc-bao','sc-duyen','sc-huy','sc-ngoc','sc-an');
INSERT INTO nhan_vien (id,user_id,employee_code)
SELECT id,id,UPPER(id) FROM nguoi_dung
WHERE id IN ('sc-admin','sc-training','sc-cashier','sc-gv1','sc-gv2','sc-gv3','sc-gv4','sc-gv5');
INSERT INTO hoc_vien (id,user_id,student_code,entrance_score)
SELECT id,id,UPPER(id),CASE WHEN id IN ('sc-bao','sc-ngoc') THEN 4.0 END
FROM nguoi_dung WHERE id IN
    ('sc-nam','sc-lan','sc-quan','sc-trang','sc-tuan','sc-linh','sc-bao','sc-duyen','sc-huy','sc-ngoc','sc-an');
INSERT INTO tai_khoan_vai_tro (account_id,role_id)
SELECT a.id,CASE a.user_id WHEN 'sc-admin' THEN 'ADMIN' WHEN 'sc-training' THEN 'TRAINING_STAFF'
    WHEN 'sc-cashier' THEN 'ACCOUNTANT' ELSE 'TEACHER' END
FROM tai_khoan a JOIN nhan_vien n ON a.user_id=n.user_id
WHERE n.id IN ('sc-admin','sc-training','sc-cashier','sc-gv1','sc-gv2','sc-gv3','sc-gv4','sc-gv5');
INSERT INTO tai_khoan_vai_tro (account_id,role_id)
SELECT a.id,'STUDENT' FROM tai_khoan a JOIN hoc_vien s ON a.user_id=s.user_id
WHERE s.id IN ('sc-nam','sc-lan','sc-quan','sc-trang','sc-tuan','sc-linh','sc-bao','sc-duyen','sc-huy','sc-ngoc','sc-an');

INSERT INTO phong_hoc (id,name,capacity) VALUES
('sc-p101','P101',25),('sc-p102','P102',30),('sc-p201','P201',20);
INSERT INTO khoa_hoc (id,name,description) VALUES
('ENG-001','Tiếng Anh giao tiếp cơ bản','Điểm cuối khóa là điểm bài thi nội bộ theo thang 0–10.'),
('ENG-002','Tiếng Anh giao tiếp nâng cao','Điểm đầu vào minh họa 5.0/10.'),
('ENG-003','Tiếng Anh công sở','Thực hành giao tiếp trong công việc.'),
('ENG-004','Tiếng Anh nền tảng A1','Ôn phát âm và ngữ pháp cơ bản.'),
('ENG-005','IELTS nền tảng','Ngưỡng đạt nội bộ 5.5/10. Đây là điểm của trung tâm.'),
('ENG-006','IELTS nâng cao','Ngưỡng đạt nội bộ 6.5/10. Đây là điểm của trung tâm.'),
('ENG-007','Luyện thi TOEIC 550+','Listening & Reading. Điểm nội bộ 0–10: ngưỡng đạt 5.6 và đầu vào minh họa 4.0.');
INSERT INTO hoc_phan (id,course_id,name,sequence_number,tuition,duration_hours) VALUES
('sc-m1','ENG-001','Giao tiếp cơ bản',1,2500000,32),('sc-m2','ENG-002','Giao tiếp nâng cao',1,3000000,32),
('sc-m3','ENG-003','Tiếng Anh công sở',1,3000000,32),('sc-m4','ENG-004','Tiếng Anh nền tảng',1,2200000,32),
('sc-m5','ENG-005','IELTS nền tảng',1,4500000,40),('sc-m6','ENG-006','IELTS nâng cao',1,5500000,40),
('sc-m7','ENG-007','TOEIC Listening & Reading',1,3500000,36);

UPDATE khoa_hoc c JOIN hoc_phan m ON m.course_id=c.id
SET c.tuition=m.tuition WHERE m.id IN ('sc-m1','sc-m2','sc-m3','sc-m4','sc-m5','sc-m6','sc-m7');

INSERT INTO lop_hoc (id,module_id,teacher_id,class_code,start_date,end_date,max_students,status,
    completion_pass_score,completion_attendance) VALUES
('sc-a','sc-m1','sc-gv1','ENG001-A','2026-09-01','2026-10-10',25,'OPEN',6.0,0),
('sc-b','sc-m1','sc-gv2','ENG001-B','2026-10-12','2026-12-09',30,'IN_PROGRESS',6.0,0),
('sc-c','sc-m1','sc-gv3','ENG001-C','2026-12-01','2027-02-01',25,'OPEN',6.0,0),
('sc-e2','sc-m2','sc-gv4','ENG002-A','2026-12-01','2027-02-01',20,'OPEN',6.0,0),
('sc-e3','sc-m3','sc-gv5','ENG003-A','2026-11-15','2027-01-15',20,'IN_PROGRESS',6.0,0),
('sc-e5','sc-m5','sc-gv3','ENG005-A','2026-12-05','2027-02-06',25,'OPEN',5.5,0),
('sc-e6','sc-m6','sc-gv4','ENG006-A','2026-12-02','2027-02-03',20,'OPEN',6.5,0),
('sc-e7','sc-m7','sc-gv5','ENG007-A','2026-12-03','2027-02-04',30,'OPEN',5.6,0);
INSERT INTO lich_hoc (id,class_id,room_id,lesson_date,start_time,end_time,status,booked_by) VALUES
('sc-lesson-a','sc-a','sc-p101','2026-10-08','08:00:00','10:00:00','COMPLETED','sc-training'),
('sc-lesson-b-past','sc-b','sc-p102','2026-11-12','14:00:00','16:00:00','COMPLETED','sc-training'),
('sc-lesson-b0','sc-b','sc-p102','2026-11-19','14:00:00','16:00:00','COMPLETED','sc-training'),
('sc-lesson-b1','sc-b','sc-p102','2026-11-26','14:00:00','16:00:00','SCHEDULED','sc-training'),
('sc-lesson-c','sc-c','sc-p101','2026-12-01','18:30:00','20:30:00','SCHEDULED','sc-training'),
('sc-lesson-e2','sc-e2','sc-p201','2026-12-01','19:00:00','21:00:00','SCHEDULED','sc-training'),
('sc-lesson-e5','sc-e5','sc-p101','2026-12-05','08:00:00','10:00:00','SCHEDULED','sc-training'),
('sc-lesson-e6','sc-e6','sc-p201','2026-12-02','18:30:00','20:30:00','SCHEDULED','sc-training'),
('sc-lesson-e7','sc-e7','sc-p102','2026-12-03','19:00:00','21:00:00','SCHEDULED','sc-training');

INSERT INTO lich_thi(id,class_id,title,starts_at,ends_at,room,exam_format)
VALUES ('sc-exam-a','sc-a','Bài thi cuối khóa nội bộ','2026-10-09 08:00:00','2026-10-09 10:00:00','P101','ONSITE');

INSERT INTO dang_ky_hoc_phan(id,student_id,class_id,registered_at,applied_tuition,status) VALUES
('sc-reg-nam','sc-nam','sc-a','2026-08-29',2500000,'CONFIRMED'),
('sc-reg-lan','sc-lan','sc-a','2026-08-29',2500000,'CONFIRMED'),
('sc-reg-quan','sc-quan','sc-b','2026-10-10',2500000,'CONFIRMED'),
('sc-reg-trang','sc-trang','sc-b','2026-10-10',2500000,'CONFIRMED'),
('sc-reg-tuan','sc-tuan','sc-c','2026-11-20',2500000,'CONFIRMED'),
('sc-reg-duyen','sc-duyen','sc-b','2026-10-10',2500000,'ON_HOLD'),
('sc-reg-huy','sc-huy','sc-e3','2026-11-10',3000000,'CANCELLED'),
('sc-reg-an','sc-an','sc-e3','2026-11-10',3000000,'CANCELLED');
-- Hóa đơn chưa thu của Bảo dùng mô hình hiện tại: chi tiết hóa đơn cần lớp.
INSERT INTO dang_ky_hoc_phan(id,student_id,class_id,registered_at,applied_tuition,status)
VALUES ('sc-reg-bao','sc-bao','sc-e7','2026-11-20',3500000,'CONFIRMED');

INSERT INTO hoa_don (id,student_id,created_at,total_due,total_paid,status)
SELECT CONCAT('sc-hd-',SUBSTRING(id,8)),student_id,registered_at,applied_tuition,
       IF(id='sc-reg-bao',0,applied_tuition),IF(id='sc-reg-bao','UNPAID','PAID')
FROM dang_ky_hoc_phan WHERE id IN ('sc-reg-nam','sc-reg-lan','sc-reg-quan','sc-reg-trang',
    'sc-reg-tuan','sc-reg-duyen','sc-reg-huy','sc-reg-an','sc-reg-bao');
INSERT INTO chi_tiet_hoa_don (id,invoice_id,enrollment_id,amount,total)
SELECT CONCAT('sc-ct-',SUBSTRING(e.id,8)),h.id,e.id,e.applied_tuition,e.applied_tuition
FROM dang_ky_hoc_phan e JOIN hoa_don h ON h.id=CONCAT('sc-hd-',SUBSTRING(e.id,8))
WHERE e.id IN ('sc-reg-nam','sc-reg-lan','sc-reg-quan','sc-reg-trang','sc-reg-tuan','sc-reg-duyen',
    'sc-reg-huy','sc-reg-an','sc-reg-bao');

INSERT INTO ca_thu_tien (id,employee_id,opening_cash,opened_at,closed_at,status,cash_received,
    cash_refunded,expected_cash,actual_cash,difference,close_note)
VALUES ('sc-shift-closed','sc-cashier',500000,'2026-11-20 08:00:00','2026-11-20 17:00:00',
    'CLOSED',2500000,2100000,900000,890000,-10000,'Thiếu 10.000 đồng khi kiểm quỹ mẫu.');
INSERT INTO ca_thu_tien (id,employee_id,opening_cash,opened_at,status)
VALUES ('sc-shift-open','sc-cashier',500000,'2026-11-21 08:00:00','OPEN');

INSERT INTO giao_dich (id,invoice_id,collected_by,amount,paid_at,method,reference_code,status,shift_id)
SELECT CONCAT('sc-gd-',SUBSTRING(id,7)),id,'sc-cashier',total_paid,
       IF(id='sc-hd-tuan','2026-11-20 09:00:00',created_at),
       IF(id='sc-hd-tuan','CASH','BANK_TRANSFER'),CONCAT('SC-THU-',UPPER(SUBSTRING(id,7))),'SUCCESS',
       IF(id='sc-hd-tuan','sc-shift-closed',NULL)
FROM hoa_don WHERE id IN ('sc-hd-nam','sc-hd-lan','sc-hd-quan','sc-hd-trang','sc-hd-tuan',
    'sc-hd-duyen','sc-hd-huy','sc-hd-an');

INSERT INTO yeu_cau_hoc_vien (id,enrollment_id,kind,reason,status,created_at,reviewed_by,reviewed_at,
    review_note,paid_amount,remaining_value,total_lessons,elapsed_lessons) VALUES
('sc-req-duyen','sc-reg-duyen','HOLD','Tạm nghỉ vì việc cá nhân.','APPROVED','2026-10-20','sc-training','2026-10-21',
    'Bảo lưu mẫu.',2500000,2500000,3,0),
('sc-req-huy','sc-reg-huy','CANCEL','Không thể tiếp tục học.','REFUNDED','2026-11-16','sc-training','2026-11-17',
    'Hoàn chuyển khoản 70% minh họa.',3000000,2100000,NULL,NULL),
('sc-req-an','sc-reg-an','CANCEL','Không thể tiếp tục học.','REFUNDED','2026-11-16','sc-training','2026-11-17',
    'Hoàn tiền mặt 70% minh họa.',3000000,2100000,NULL,NULL);
INSERT INTO hoan_tien_demo (id,request_id,invoice_id,amount,employee_id,note,created_at,shift_id,method) VALUES
('sc-ref-huy','sc-req-huy','sc-hd-huy',2100000,'sc-cashier','SC-HOAN-CK-HUY','2026-11-20 10:00:00',
    'sc-shift-closed','BANK_TRANSFER'),
('sc-ref-an','sc-req-an','sc-hd-an',2100000,'sc-cashier','SC-HOAN-TM-AN','2026-11-20 11:00:00',
    'sc-shift-closed','CASH');

INSERT INTO diem_thi(exam_id,enrollment_id,score) VALUES
('sc-exam-a','sc-reg-nam',7.5),('sc-exam-a','sc-reg-lan',4.5);
INSERT INTO diem_danh(lesson_id,enrollment_id,attendance_status) VALUES
('sc-lesson-a','sc-reg-nam','PRESENT'),('sc-lesson-a','sc-reg-lan','PRESENT');
INSERT INTO thong_bao (student_id,message) VALUES
('sc-quan','Lịch học ENG001-B đã được cập nhật.'),
('sc-tuan','Đã ghi nhận học phí tại quầy cho lớp ENG001-C.'),
('sc-duyen','Yêu cầu bảo lưu mẫu đã được duyệt.'),
('sc-huy','Kế toán đã ghi nhận hoàn 2.100.000 đồng qua chuyển khoản.');

INSERT INTO ma_giam_gia (id,code,course_id,amount,starts_at,expires_at,max_uses,status)
VALUES ('sc-toeic-code','SC-TOEIC','ENG-007',200000,'2026-11-01','2027-02-05',5,'ACTIVE');
COMMIT;

SELECT id,invoice_number,status,total_due,total_paid FROM hoa_don
WHERE id IN ('sc-hd-bao','sc-hd-huy','sc-hd-an');
