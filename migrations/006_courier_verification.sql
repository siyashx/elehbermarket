-- Existing couriers have already been onboarded. New registrations set REQUIRED.
ALTER TABLE couriers
 ADD COLUMN IF NOT EXISTS verification_status VARCHAR(16),
 ADD COLUMN IF NOT EXISTS selfie_ref VARCHAR(512),
 ADD COLUMN IF NOT EXISTS front_ref VARCHAR(512),
 ADD COLUMN IF NOT EXISTS back_ref VARCHAR(512);
ALTER TABLE orders
 ADD COLUMN IF NOT EXISTS courier_note VARCHAR(500),
 ADD COLUMN IF NOT EXISTS cancel_code VARCHAR(32),
 ADD COLUMN IF NOT EXISTS receipt_ref VARCHAR(512),
 MODIFY COLUMN goods_amount DECIMAL(18,2);
CREATE TABLE IF NOT EXISTS rejected_offers (
 order_id BIGINT NOT NULL,
 courier_id BIGINT NOT NULL,
 PRIMARY KEY(order_id,courier_id),
 CONSTRAINT fk_rejected_order FOREIGN KEY(order_id) REFERENCES orders(id) ON DELETE CASCADE,
 CONSTRAINT fk_rejected_courier FOREIGN KEY(courier_id) REFERENCES couriers(id) ON DELETE CASCADE
) ENGINE=InnoDB;
CREATE INDEX IF NOT EXISTS inbox_chat ON market_alerts(role,owner_id,event,read_at,order_id);
