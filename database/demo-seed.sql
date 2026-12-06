-- LOCAL DEMO ONLY: all seeded users use the password 123456.
-- Never use this password or hash in a deployed/non-demo database.
SET @demo_password_hash = '$2a$10$vwhJuMdbeYYw/acop5k.MO68JY8e/UPZsU35lsw4WBpRYpjyNH0fG';
INSERT INTO nguoi_dung (id, full_name, phone) VALUES
 ('demo-user-student','Đặng Minh Việt','000000004'), ('demo-user-racer','Trần Khánh Vy','000000006'),
 ('demo-user-teacher','Giảng viên Demo','000000005'), ('demo-user-accountant','Kế toán Demo','000000003'),
 ('demo-user-admin','Quản trị viên Demo','000000001'), ('demo-user-training','Nhân viên đào tạo Demo','000000002');
INSERT INTO nguoi_dung (id,full_name,phone) VALUES
 ('demo-user-admin-test','Admin kiem thu','000000000');
INSERT INTO tai_khoan (id,user_id,username,password_hash) VALUES
 ('demo-acc-student','demo-user-student','demo.student',@demo_password_hash),
 ('demo-acc-racer','demo-user-racer','demo.student2',@demo_password_hash),
 ('demo-acc-teacher','demo-user-teacher','demo.teacher',@demo_password_hash),
 ('demo-acc-accountant','demo-user-accountant','demo.accountant',@demo_password_hash),
 ('demo-acc-admin','demo-user-admin','demo.admin',@demo_password_hash),
 ('demo-acc-training','demo-user-training','demo.training',@demo_password_hash),
 ('demo-acc-admin-test','demo-user-admin-test','000000000',@demo_password_hash);
INSERT INTO vai_tro (id,name) VALUES
 ('STUDENT','Student'),('TEACHER','Teacher'),('ACCOUNTANT','Accountant'),
 ('ADMIN','Administrator'),('TRAINING_STAFF','Training staff');
INSERT INTO tai_khoan_vai_tro (account_id,role_id) VALUES
 ('demo-acc-student','STUDENT'),('demo-acc-racer','STUDENT'),('demo-acc-teacher','TEACHER'),
 ('demo-acc-accountant','ACCOUNTANT'),('demo-acc-admin','ADMIN'),
 ('demo-acc-training','TRAINING_STAFF'),('demo-acc-admin-test','ADMIN');
INSERT INTO hoc_vien (id,user_id,student_code) VALUES
 ('demo-student','demo-user-student','DEMO-HV01'),('demo-racer','demo-user-racer','DEMO-HV02');
INSERT INTO nhan_vien (id,user_id,employee_code) VALUES
 ('demo-teacher','demo-user-teacher','DEMO-GV01'),('demo-accountant','demo-user-accountant','DEMO-KT01'),
 ('demo-admin','demo-user-admin','DEMO-AD01'),('demo-training','demo-user-training','DEMO-DT01'),
 ('demo-admin-test','demo-user-admin-test','DEMO-AD02');
INSERT INTO khoa_hoc (id,name,tuition) VALUES ('demo-course','Tiếng Anh giao tiếp',1000000.00);
INSERT INTO hoc_phan (id,course_id,name,sequence_number,tuition,duration_hours)
 VALUES ('demo-module','demo-course','Giao tiep can ban',1,1000000.00,24);
INSERT INTO lop_hoc (id,module_id,teacher_id,class_code,start_date,end_date,max_students) VALUES
 ('demo-class','demo-module','demo-teacher','DEMO-GT01',CURRENT_DATE + INTERVAL 7 DAY,CURRENT_DATE + INTERVAL 35 DAY,12),
 ('demo-last-seat','demo-module','demo-teacher','DEMO-GT02',CURRENT_DATE + INTERVAL 8 DAY,CURRENT_DATE + INTERVAL 36 DAY,1);
INSERT INTO phong_hoc (id,name,capacity) VALUES ('demo-room','Phong 101',15);
INSERT INTO lich_hoc (id,class_id,room_id,lesson_date,start_time,end_time) VALUES
 ('demo-lesson','demo-class','demo-room',CURRENT_DATE + INTERVAL 7 DAY,'18:00','20:00'),
 ('demo-lesson-race','demo-last-seat','demo-room',CURRENT_DATE + INTERVAL 8 DAY,'18:00','20:00');
