CREATE TABLE IF NOT EXISTS app_sessions (
 token_hash VARCHAR(255) NOT NULL PRIMARY KEY, role VARCHAR(255), owner_id BIGINT,
 expires_at DATETIME(6), INDEX idx_app_session_owner(role,owner_id), INDEX idx_app_session_expiry(expires_at)
);
