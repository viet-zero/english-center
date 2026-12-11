ALTER TABLE lop_hoc ADD submitted_at DATETIME, ADD reviewed_at DATETIME, ADD reviewed_by VARCHAR(36),
 ADD FOREIGN KEY(reviewed_by) REFERENCES nhan_vien(id);
