CREATE TABLE IF NOT EXISTS admin_users (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, username VARCHAR(255) UNIQUE,
 password_hash VARCHAR(255), enabled BIT NOT NULL DEFAULT b'1'
);
INSERT IGNORE INTO admin_users(id,username,password_hash,enabled) VALUES(1,'admin','!',b'1');
ALTER TABLE merchant_stores ADD COLUMN IF NOT EXISTS disabled BIT NOT NULL DEFAULT b'0';
