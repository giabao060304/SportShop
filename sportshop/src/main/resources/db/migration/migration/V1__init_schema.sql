-- Cấu hình hệ thống (đổi được mà không sửa code)
CREATE TABLE settings (
    setting_key   VARCHAR(50)  PRIMARY KEY,
    setting_value VARCHAR(255) NOT NULL,
    description   VARCHAR(200)
);
INSERT INTO settings VALUES
 ('SHOP_NAME',               'Sport Shop',  'Tên shop'),
 ('SHOP_PHONE',              '0900000000',  'SĐT shop (khách liên hệ đổi trả)'),
 ('SHIPPING_FEE',            '30000',       'Phí ship cố định'),
 ('FREE_SHIP_THRESHOLD',     '1000000',     'Miễn phí ship từ giá trị đơn'),
 ('PAYMENT_TIMEOUT_MINUTES', '30',          'Hủy đơn online chưa thanh toán sau N phút');

CREATE TABLE users (
    id         BIGSERIAL PRIMARY KEY,
    email      VARCHAR(100) NOT NULL UNIQUE,
    password   VARCHAR(255) NOT NULL,
    full_name  VARCHAR(100) NOT NULL,
    phone      VARCHAR(15),
    role       VARCHAR(20)  NOT NULL DEFAULT 'CUSTOMER',
    enabled    BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP    NOT NULL DEFAULT now(),
    CONSTRAINT ck_users_role CHECK (role IN ('CUSTOMER','STAFF','ADMIN'))
);

CREATE TABLE addresses (
    id            BIGSERIAL PRIMARY KEY,
    user_id       BIGINT       NOT NULL REFERENCES users(id),
    receiver_name VARCHAR(100) NOT NULL,
    phone         VARCHAR(15)  NOT NULL,
    province      VARCHAR(100) NOT NULL,
    district      VARCHAR(100) NOT NULL,
    ward          VARCHAR(100) NOT NULL,
    street        VARCHAR(200) NOT NULL,
    is_default    BOOLEAN      NOT NULL DEFAULT FALSE
);
CREATE INDEX ix_addresses_user ON addresses(user_id);

CREATE TABLE categories (
    id        BIGSERIAL PRIMARY KEY,
    name      VARCHAR(100) NOT NULL,
    slug      VARCHAR(120) NOT NULL UNIQUE,
    parent_id BIGINT REFERENCES categories(id)
);

CREATE TABLE brands (
    id       BIGSERIAL PRIMARY KEY,
    name     VARCHAR(100) NOT NULL UNIQUE,
    logo_url VARCHAR(255)
);

CREATE TABLE products (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(200)  NOT NULL,
    slug        VARCHAR(220)  NOT NULL UNIQUE,
    description TEXT,
    category_id BIGINT        NOT NULL REFERENCES categories(id),
    brand_id    BIGINT        REFERENCES brands(id),
    gender      VARCHAR(10)   NOT NULL DEFAULT 'UNISEX',   -- MEN/WOMEN/UNISEX/KIDS
    sport_type  VARCHAR(50),
    price       NUMERIC(12,0) NOT NULL CHECK (price >= 0), -- mọi size cùng giá
    active      BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMP     NOT NULL DEFAULT now()
);
CREATE INDEX ix_products_category ON products(category_id);
CREATE INDEX ix_products_name ON products(name);

CREATE TABLE product_variants (
    id             BIGSERIAL PRIMARY KEY,
    product_id     BIGINT      NOT NULL REFERENCES products(id),
    sku            VARCHAR(50) NOT NULL UNIQUE,
    size           VARCHAR(10) NOT NULL,
    color          VARCHAR(30) NOT NULL,
    stock_quantity INT         NOT NULL DEFAULT 0 CHECK (stock_quantity >= 0), -- chặn bán âm kho
    active         BOOLEAN     NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_variant_combo UNIQUE (product_id, size, color)
);

CREATE TABLE product_images (
    id         BIGSERIAL PRIMARY KEY,
    product_id BIGINT       NOT NULL REFERENCES products(id),
    url        VARCHAR(255) NOT NULL,
    is_main    BOOLEAN      NOT NULL DEFAULT FALSE,
    sort_order INT          NOT NULL DEFAULT 0
);

CREATE TABLE carts (
    id      BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE REFERENCES users(id)
);

CREATE TABLE cart_items (
    id         BIGSERIAL PRIMARY KEY,
    cart_id    BIGINT NOT NULL REFERENCES carts(id),
    variant_id BIGINT NOT NULL REFERENCES product_variants(id),
    quantity   INT    NOT NULL CHECK (quantity > 0),
    CONSTRAINT uq_cart_item UNIQUE (cart_id, variant_id)
);

CREATE TABLE coupons (
    id               BIGSERIAL PRIMARY KEY,
    code             VARCHAR(30)   NOT NULL UNIQUE,
    discount_type    VARCHAR(10)   NOT NULL CHECK (discount_type IN ('PERCENT','FIXED')),
    discount_value   NUMERIC(12,0) NOT NULL,
    max_discount     NUMERIC(12,0),
    min_order_amount NUMERIC(12,0) NOT NULL DEFAULT 0,
    usage_limit      INT,
    used_count       INT           NOT NULL DEFAULT 0,
    per_user_limit   INT           NOT NULL DEFAULT 1,
    start_date       TIMESTAMP     NOT NULL,
    end_date         TIMESTAMP     NOT NULL,
    active           BOOLEAN       NOT NULL DEFAULT TRUE
);

CREATE TABLE orders (
    id               BIGSERIAL PRIMARY KEY,
    order_code       VARCHAR(20)   NOT NULL UNIQUE,
    user_id          BIGINT        NOT NULL REFERENCES users(id),
    receiver_name    VARCHAR(100)  NOT NULL,   -- địa chỉ giao: SAO CHÉP vào đơn
    receiver_phone   VARCHAR(15)   NOT NULL,
    shipping_address VARCHAR(400)  NOT NULL,
    subtotal         NUMERIC(12,0) NOT NULL,
    discount_amount  NUMERIC(12,0) NOT NULL DEFAULT 0,
    shipping_fee     NUMERIC(12,0) NOT NULL DEFAULT 0,
    total_amount     NUMERIC(12,0) NOT NULL,
    coupon_id        BIGINT        REFERENCES coupons(id),
    status           VARCHAR(20)   NOT NULL DEFAULT 'PENDING',
    payment_method   VARCHAR(20)   NOT NULL DEFAULT 'COD',
    payment_status   VARCHAR(20)   NOT NULL DEFAULT 'UNPAID',
    expires_at       TIMESTAMP,                -- hạn thanh toán online (quá hạn thì hủy)
    note             VARCHAR(255),
    created_at       TIMESTAMP     NOT NULL DEFAULT now(),
    CONSTRAINT ck_orders_status CHECK (status IN
        ('PENDING','CONFIRMED','PACKING','SHIPPING','COMPLETED','CANCELLED')),
    CONSTRAINT ck_orders_pay_method CHECK (payment_method IN ('COD','VNPAY')),
    CONSTRAINT ck_orders_pay_status CHECK (payment_status IN ('UNPAID','PAID','REFUNDED'))
);
CREATE INDEX ix_orders_user ON orders(user_id, created_at DESC);
CREATE INDEX ix_orders_status ON orders(status);

CREATE TABLE order_items (
    id           BIGSERIAL PRIMARY KEY,
    order_id     BIGINT        NOT NULL REFERENCES orders(id),
    variant_id   BIGINT        NOT NULL REFERENCES product_variants(id),
    product_name VARCHAR(200)  NOT NULL,   -- chụp lại tại thời điểm mua
    size         VARCHAR(10)   NOT NULL,
    color        VARCHAR(30)   NOT NULL,
    unit_price   NUMERIC(12,0) NOT NULL,
    quantity     INT           NOT NULL CHECK (quantity > 0)
);
CREATE INDEX ix_order_items_order ON order_items(order_id);

CREATE TABLE order_status_history (
    id          BIGSERIAL PRIMARY KEY,
    order_id    BIGINT      NOT NULL REFERENCES orders(id),
    from_status VARCHAR(20),
    to_status   VARCHAR(20) NOT NULL,
    changed_by  BIGINT,
    changed_at  TIMESTAMP   NOT NULL DEFAULT now(),
    note        VARCHAR(255)
);

CREATE TABLE payments (
    id               BIGSERIAL PRIMARY KEY,
    order_id         BIGINT        NOT NULL REFERENCES orders(id),
    method           VARCHAR(20)   NOT NULL,
    amount           NUMERIC(12,0) NOT NULL CHECK (amount >= 0),
    status           VARCHAR(20)   NOT NULL DEFAULT 'PENDING',  -- PENDING/SUCCESS/FAILED/REFUNDED
    transaction_code VARCHAR(100),
    gateway_response TEXT,
    paid_at          TIMESTAMP,
    created_at       TIMESTAMP     NOT NULL DEFAULT now()
);
CREATE INDEX ix_payments_order ON payments(order_id);
-- Chống xử lý callback 2 lần (idempotent)
CREATE UNIQUE INDEX ux_payments_txn ON payments(method, transaction_code) WHERE transaction_code IS NOT NULL;

CREATE TABLE coupon_usages (
    id              BIGSERIAL PRIMARY KEY,
    coupon_id       BIGINT        NOT NULL REFERENCES coupons(id),
    user_id         BIGINT        NOT NULL REFERENCES users(id),
    order_id        BIGINT        NOT NULL UNIQUE REFERENCES orders(id),
    discount_amount NUMERIC(12,0) NOT NULL,
    used_at         TIMESTAMP     NOT NULL DEFAULT now()
);

CREATE TABLE reviews (
    id            BIGSERIAL PRIMARY KEY,
    product_id    BIGINT    NOT NULL REFERENCES products(id),
    user_id       BIGINT    NOT NULL REFERENCES users(id),
    order_item_id BIGINT    NOT NULL UNIQUE REFERENCES order_items(id),
    rating        INT       NOT NULL CHECK (rating BETWEEN 1 AND 5),
    comment       VARCHAR(1000),
    created_at    TIMESTAMP NOT NULL DEFAULT now()
);

CREATE TABLE wishlists (
    user_id    BIGINT    NOT NULL REFERENCES users(id),
    product_id BIGINT    NOT NULL REFERENCES products(id),
    created_at TIMESTAMP NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, product_id)
);

CREATE TABLE stock_movements (
    id           BIGSERIAL PRIMARY KEY,
    variant_id   BIGINT      NOT NULL REFERENCES product_variants(id),
    change_qty   INT         NOT NULL CHECK (change_qty <> 0),
    stock_after  INT         NOT NULL,
    reason       VARCHAR(20) NOT NULL CHECK (reason IN ('IMPORT','ORDER','CANCEL','ADJUST')),
    ref_order_id BIGINT      REFERENCES orders(id),
    note         VARCHAR(255),
    created_by   BIGINT      REFERENCES users(id),
    created_at   TIMESTAMP   NOT NULL DEFAULT now()
);
CREATE INDEX ix_stock_variant ON stock_movements(variant_id, created_at DESC);