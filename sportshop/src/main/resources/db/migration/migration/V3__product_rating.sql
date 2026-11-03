-- Điểm đánh giá lưu sẵn trên sản phẩm để danh sách không phải tính lại mỗi lần
ALTER TABLE products ADD COLUMN rating_avg NUMERIC(3,2) NOT NULL DEFAULT 0;
ALTER TABLE products ADD COLUMN review_count INT NOT NULL DEFAULT 0;

CREATE INDEX ix_reviews_product ON reviews(product_id, created_at DESC);