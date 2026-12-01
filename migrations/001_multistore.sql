-- MariaDB 11.4. Apply as schema owner before starting this version.
-- Additive and repeatable; existing catalog belongs to store 1.
CREATE TABLE IF NOT EXISTS merchant_stores (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 name VARCHAR(255), phone VARCHAR(255) UNIQUE, address VARCHAR(500),
 password_hash VARCHAR(255), open BIT NOT NULL DEFAULT b'1'
);
CREATE TABLE IF NOT EXISTS merchant_sessions (
 token_hash VARCHAR(255) NOT NULL PRIMARY KEY, store_id BIGINT,
 expires_at DATETIME(6), INDEX idx_session_store (store_id), INDEX idx_session_expiry (expires_at)
);
INSERT IGNORE INTO merchant_stores (id,name,phone,address,password_hash,open)
 VALUES (1,'Ələhbər Market','elehbermarket','Ünvanı mağaza profilində daxil edin','!',b'1');
ALTER TABLE products ADD COLUMN IF NOT EXISTS store_id BIGINT;
ALTER TABLE products ADD COLUMN IF NOT EXISTS available BIT DEFAULT b'1';
ALTER TABLE products ADD COLUMN IF NOT EXISTS archived BIT DEFAULT b'0';
UPDATE products SET store_id=1 WHERE store_id IS NULL;
UPDATE products SET available=b'1' WHERE available IS NULL;
UPDATE products SET archived=b'0' WHERE archived IS NULL;
CREATE INDEX IF NOT EXISTS idx_product_store ON products(store_id);
ALTER TABLE orders ADD COLUMN IF NOT EXISTS store_id BIGINT;
ALTER TABLE orders ADD COLUMN IF NOT EXISTS preparation_status VARCHAR(255);
UPDATE orders SET store_id=1 WHERE store_id IS NULL;
UPDATE orders SET preparation_status='READY' WHERE preparation_status IS NULL;
CREATE INDEX IF NOT EXISTS idx_order_store ON orders(store_id);
ALTER TABLE order_products ADD COLUMN IF NOT EXISTS snapshot_name VARCHAR(255);
ALTER TABLE order_products ADD COLUMN IF NOT EXISTS snapshot_price DOUBLE;
ALTER TABLE order_products ADD COLUMN IF NOT EXISTS snapshot_unit VARCHAR(255);
ALTER TABLE order_products ADD COLUMN IF NOT EXISTS snapshot_image_url VARCHAR(255);
ALTER TABLE order_products ADD COLUMN IF NOT EXISTS snapshot_category VARCHAR(255);
UPDATE order_products op JOIN products p ON p.id=op.product_id
 SET op.snapshot_name=p.name,op.snapshot_price=p.price,op.snapshot_unit=p.unit,
 op.snapshot_image_url=p.image_url,op.snapshot_category=p.category
 WHERE op.snapshot_name IS NULL;

ALTER TABLE orders MODIFY COLUMN address VARCHAR(2000);
