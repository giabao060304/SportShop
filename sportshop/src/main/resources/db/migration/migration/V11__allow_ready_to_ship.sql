-- OrderStatus đã có bước chờ lấy hàng giữa đóng gói và vận chuyển.
ALTER TABLE orders DROP CONSTRAINT IF EXISTS ck_orders_status;
ALTER TABLE orders ADD CONSTRAINT ck_orders_status CHECK (status IN (
    'PENDING', 'CONFIRMED', 'PACKING', 'READY_TO_SHIP', 'SHIPPING',
    'COMPLETED', 'CANCELLED', 'DELIVERY_FAILED', 'RETURNED'
));
