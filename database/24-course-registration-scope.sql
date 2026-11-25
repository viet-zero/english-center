-- Đánh dấu các đăng ký tạo sau khi chuyển quy tắc. Hồ sơ cũ giữ nguyên phạm vi.
ALTER TABLE dang_ky_hoc_phan ADD COLUMN course_priced BOOLEAN NOT NULL DEFAULT FALSE;
