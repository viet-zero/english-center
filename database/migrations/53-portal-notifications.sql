CREATE TABLE IF NOT EXISTS app_notification (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  recipient_user_id VARCHAR(36) NOT NULL,
  event_key VARCHAR(64) NOT NULL,
  type VARCHAR(32) NOT NULL DEFAULT 'ACTIVITY',
  message VARCHAR(500) NOT NULL,
  href VARCHAR(80) DEFAULT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  read_at DATETIME DEFAULT NULL,
  UNIQUE KEY uq_app_notification_event (recipient_user_id,event_key),
  KEY idx_app_notification_inbox (recipient_user_id,created_at,id),
  KEY idx_app_notification_unread (recipient_user_id,read_at),
  CONSTRAINT fk_app_notification_user FOREIGN KEY (recipient_user_id) REFERENCES nguoi_dung(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

