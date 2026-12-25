ALTER TABLE products ADD COLUMN IF NOT EXISTS ball_type VARCHAR(30);

CREATE TABLE IF NOT EXISTS review_media (
    id          BIGSERIAL PRIMARY KEY,
    review_id   BIGINT NOT NULL REFERENCES reviews(id) ON DELETE CASCADE,
    media_url   VARCHAR(1000) NOT NULL,
    media_type  VARCHAR(10) NOT NULL,
    sort_order  INT NOT NULL
);

CREATE INDEX IF NOT EXISTS ix_review_media_review_sort ON review_media (review_id, sort_order);
