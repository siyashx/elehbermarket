CREATE TABLE IF NOT EXISTS push_devices (
 token_hash VARCHAR(64) PRIMARY KEY, token VARCHAR(2048) NOT NULL,
 role VARCHAR(16) NOT NULL, owner_id BIGINT NOT NULL, platform VARCHAR(16) NOT NULL,
 session_hash VARCHAR(64) NOT NULL, updated_at DATETIME(6) NOT NULL,
 INDEX push_recipient (role,owner_id), INDEX push_session (session_hash)
);
CREATE TABLE IF NOT EXISTS market_alerts (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, role VARCHAR(16) NOT NULL,
 owner_id BIGINT NOT NULL, order_id BIGINT NULL, legacy_notification_id BIGINT NULL UNIQUE, event VARCHAR(40) NOT NULL,
 title VARCHAR(255) NOT NULL, message VARCHAR(1000) NOT NULL,
 created_at DATETIME(6) NOT NULL, read_at DATETIME(6) NULL,
 dispatched BIT NOT NULL DEFAULT 0, attempts INT NOT NULL DEFAULT 0, next_attempt_at DATETIME(6) NOT NULL,
 INDEX alert_recipient (role,owner_id,id), INDEX alert_dispatch (dispatched,next_attempt_at)
);
CREATE TABLE IF NOT EXISTS push_receipts (id VARCHAR(100) PRIMARY KEY);

-- Preserve historical customer inbox entries, already read; new pushes are not sent for history.
INSERT IGNORE INTO market_alerts (role,owner_id,legacy_notification_id,event,title,message,created_at,read_at,dispatched,attempts,next_attempt_at)
SELECT 'CUSTOMER',customer_id,id,'LEGACY',COALESCE(title,'Bildiriş'),LEFT(COALESCE(message,''),1000),
 UTC_TIMESTAMP(6),UTC_TIMESTAMP(6),1,0,UTC_TIMESTAMP(6)
FROM notifications WHERE customer_id IS NOT NULL;
