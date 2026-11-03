ALTER TABLE order_items
    ADD COLUMN printing_type     VARCHAR(30) NOT NULL DEFAULT 'NONE',
    ADD COLUMN print_name        VARCHAR(30),
    ADD COLUMN print_number      VARCHAR(2),
    ADD COLUMN print_description VARCHAR(255);

ALTER TABLE cart_items
    ADD COLUMN printing_type     VARCHAR(30) NOT NULL DEFAULT 'NONE',
    ADD COLUMN print_name        VARCHAR(30),
    ADD COLUMN print_number      VARCHAR(2),
    ADD COLUMN print_description VARCHAR(255);

-- Cùng một size nhưng khác kiểu in phải là dòng giỏ hàng khác nhau,
-- nên bỏ ràng buộc "mỗi (giỏ, biến thể) chỉ một dòng".
ALTER TABLE cart_items DROP CONSTRAINT uq_cart_item;