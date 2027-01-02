-- MobileHub, SP10.1.0, DR05 F04/F06/DEC-05.
-- MANUAL additive migration for a BACKUP/isolated MySQL 8 copy of database/schema.sql.
-- Do not run on a fresh schema or after Hibernate ddl-auto=update already added these columns.
-- Stop writers first. Validate SHOW CREATE TABLE and backup/restore procedure before execution.
-- MySQL DDL auto-commits. Review/apply step by step; NOT a production rollout script.
-- Legacy fields intentionally stay NULL. Never invent SKU, binding or resulting quantity.

ALTER TABLE sale_request
    ADD COLUMN actor_id VARCHAR(255) NULL,
    ADD COLUMN quote_id VARCHAR(36) NULL,
    ADD COLUMN session_fingerprint VARCHAR(64) NULL,
    ADD COLUMN cart_id VARCHAR(36) NULL,
    ADD COLUMN cart_revision BIGINT NULL,
    ADD CONSTRAINT uq_sale_request_quote UNIQUE (quote_id),
    ADD CONSTRAINT uq_sale_actor_id_request UNIQUE (actor_id, request_id);

ALTER TABLE stock_receipt
    ADD COLUMN actor_id VARCHAR(255) NULL,
    ADD COLUMN request_id VARCHAR(36) NULL,
    ADD COLUMN resulting_quantity BIGINT NULL,
    ADD CONSTRAINT uq_receipt_actor_request UNIQUE (actor_id, request_id);

CREATE TABLE order_line_snapshot (
    line_id VARCHAR(255) NOT NULL,
    order_id VARCHAR(255) NOT NULL,
    product_id VARCHAR(255) NOT NULL,
    sku VARCHAR(50) NOT NULL,
    name VARCHAR(150) NOT NULL,
    unit_price BIGINT NOT NULL,
    quantity BIGINT NOT NULL,
    subtotal BIGINT NOT NULL,
    PRIMARY KEY (line_id),
    KEY idx_snapshot_order (order_id),
    CONSTRAINT fk_snapshot_line FOREIGN KEY (line_id) REFERENCES order_line (order_line_id),
    CONSTRAINT fk_snapshot_order FOREIGN KEY (order_id) REFERENCES orders (order_id),
    CONSTRAINT ck_snapshot_amount CHECK (unit_price > 0 AND quantity > 0 AND subtotal = unit_price * quantity)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Diagnostic only; no INSERT/UPDATE to historical records.
SELECT o.order_id, ol.order_lines_order_line_id AS line_id
FROM orders o
JOIN orders_order_lines ol ON ol.order_order_id = o.order_id
LEFT JOIN order_line_snapshot s ON s.line_id = ol.order_lines_order_line_id AND s.order_id = o.order_id
WHERE o.order_status = 'COMPLETED' AND s.line_id IS NULL;

SELECT id, order_id FROM sale_request WHERE quote_id IS NULL OR actor_id IS NULL;
SELECT id FROM stock_receipt WHERE resulting_quantity IS NULL;
