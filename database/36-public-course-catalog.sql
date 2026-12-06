ALTER TABLE khoa_hoc ADD COLUMN catalog_listed BOOLEAN NOT NULL DEFAULT TRUE;

START TRANSACTION;
UPDATE khoa_hoc SET catalog_listed=FALSE;
INSERT INTO khoa_hoc (id, name, status, catalog_listed) VALUES
    ('catalog-2026-01', 'Tiếng Anh Mất Gốc & Căn Bản', 'ACTIVE', TRUE),
    ('catalog-2026-02', 'Luyện Thi TOEIC', 'ACTIVE', TRUE),
    ('catalog-2026-03', 'Tiếng Anh Giao Tiếp', 'ACTIVE', TRUE),
    ('catalog-2026-04', 'Tiếng Anh Công Sở', 'ACTIVE', TRUE),
    ('catalog-2026-05', 'Luyện Thi IELTS', 'ACTIVE', TRUE),
    ('catalog-2026-06', 'Luyện Phát Âm', 'ACTIVE', TRUE),
    ('catalog-2026-07', 'Tiếng Anh Trẻ Em', 'ACTIVE', TRUE),
    ('catalog-2026-08', 'Luyện Thi PTE', 'ACTIVE', TRUE),
    ('catalog-2026-09', 'Tiếng Anh CNTT', 'ACTIVE', TRUE),
    ('catalog-2026-10', 'Phỏng Vấn & Viết CV', 'ACTIVE', TRUE)
ON DUPLICATE KEY UPDATE catalog_listed=TRUE, status='ACTIVE';
COMMIT;
