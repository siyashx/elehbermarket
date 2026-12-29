-- Backwards compatible with existing catalogue orders. Apply before deploying.
ALTER TABLE orders
  MODIFY COLUMN description VARCHAR(1000),
  ADD COLUMN IF NOT EXISTS order_type VARCHAR(16),
  ADD COLUMN IF NOT EXISTS building VARCHAR(80),
  ADD COLUMN IF NOT EXISTS block_number VARCHAR(80),
  ADD COLUMN IF NOT EXISTS floor_number VARCHAR(80),
  ADD COLUMN IF NOT EXISTS block_code VARCHAR(80),
  ADD COLUMN IF NOT EXISTS expires_at DATETIME(6),
  ADD COLUMN IF NOT EXISTS cancel_reason VARCHAR(255),
  ADD COLUMN IF NOT EXISTS request_id VARCHAR(64),
  ADD COLUMN IF NOT EXISTS goods_amount DECIMAL(5,2);
CREATE UNIQUE INDEX IF NOT EXISTS shopping_request ON orders(customer_id,request_id);
CREATE INDEX IF NOT EXISTS waiting_orders ON orders(status,courier_id,expires_at);
CREATE INDEX IF NOT EXISTS courier_orders ON orders(courier_id,id);

CREATE TABLE IF NOT EXISTS order_messages (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  order_id BIGINT NOT NULL,
  sender_role VARCHAR(16) NOT NULL,
  request_id VARCHAR(64) NOT NULL,
  body VARCHAR(1000) NOT NULL,
  created_at DATETIME(6) NOT NULL,
  CONSTRAINT fk_message_order FOREIGN KEY(order_id) REFERENCES orders(id) ON DELETE CASCADE,
  UNIQUE KEY sent_message(order_id,sender_role,request_id),
  INDEX chat_history(order_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
