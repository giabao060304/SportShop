-- Lý do thay đổi kho: thêm RETURN
ALTER TABLE stock_movements DROP CONSTRAINT IF EXISTS stock_movements_reason_check;
ALTER TABLE stock_movements ADD CONSTRAINT ck_stock_movements_reason
    CHECK (reason IN ('IMPORT','ORDER','CANCEL','RETURN','ADJUST'));

-- Giá riêng cho biến thể (NULL = dùng giá của sản phẩm)
ALTER TABLE product_variants ADD COLUMN price NUMERIC(12,0) CHECK (price >= 0);

-- Bộ đếm mã đơn theo ngày
CREATE TABLE order_counters (
    order_date DATE PRIMARY KEY,
    last_no    INT  NOT NULL
);