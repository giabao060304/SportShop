ALTER TABLE orders DROP CONSTRAINT IF EXISTS ck_orders_status;
ALTER TABLE orders ADD CONSTRAINT ck_orders_status CHECK (status IN
    ('PENDING','CONFIRMED','PACKING','SHIPPING','COMPLETED','CANCELLED','DELIVERY_FAILED','RETURNED'));

CREATE TABLE return_requests (
    id         BIGSERIAL PRIMARY KEY,
    order_id   BIGINT       NOT NULL UNIQUE REFERENCES orders(id), -- mỗi đơn 1 yêu cầu
    user_id    BIGINT       NOT NULL REFERENCES users(id),
    reason     VARCHAR(500) NOT NULL,
    status     VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
               CHECK (status IN ('PENDING','APPROVED','REJECTED')),
    staff_note VARCHAR(500),
    decided_by BIGINT REFERENCES users(id),
    decided_at TIMESTAMP,
    created_at TIMESTAMP    NOT NULL DEFAULT now()
);
CREATE INDEX ix_return_status ON return_requests(status, created_at DESC);

CREATE TABLE return_request_images (
    return_request_id BIGINT       NOT NULL REFERENCES return_requests(id) ON DELETE CASCADE,
    url               VARCHAR(255) NOT NULL
);