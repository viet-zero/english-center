CREATE TABLE dot_thi_thu (
 id VARCHAR(36) PRIMARY KEY, course_id VARCHAR(36) NOT NULL, teacher_id VARCHAR(36) NOT NULL,
 room_id VARCHAR(36) NOT NULL, title VARCHAR(150) NOT NULL, capacity INT NOT NULL,
 grading_model ENUM('GENERAL_10','TOEIC_LR','IELTS') NOT NULL,
 opens_at DATETIME NOT NULL, closes_at DATETIME NOT NULL, starts_at DATETIME NOT NULL, ends_at DATETIME NOT NULL,
 published_at DATETIME, CHECK(capacity>0), CHECK(opens_at<closes_at AND closes_at<=starts_at AND starts_at<ends_at),
 FOREIGN KEY(course_id) REFERENCES khoa_hoc(id), FOREIGN KEY(teacher_id) REFERENCES nhan_vien(id),
 FOREIGN KEY(room_id) REFERENCES phong_hoc(id), INDEX(course_id,starts_at), INDEX(room_id,starts_at), INDEX(teacher_id,starts_at)
) ENGINE=InnoDB;
CREATE TABLE dang_ky_thi_thu (
 exam_id VARCHAR(36) NOT NULL, student_id VARCHAR(36) NOT NULL, registered_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 components JSON, score DECIMAL(5,2), PRIMARY KEY(exam_id,student_id),
 FOREIGN KEY(exam_id) REFERENCES dot_thi_thu(id), FOREIGN KEY(student_id) REFERENCES hoc_vien(id)
) ENGINE=InnoDB;
