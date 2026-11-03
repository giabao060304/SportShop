-- Tài khoản đăng nhập bằng Google không có mật khẩu
ALTER TABLE users ALTER COLUMN password DROP NOT NULL;
ALTER TABLE users ADD COLUMN google_id VARCHAR(50) UNIQUE;

-- Mã OTP đặt lại mật khẩu
CREATE TABLE password_reset_otps (
    id         BIGSERIAL PRIMARY KEY,
    email      VARCHAR(100) NOT NULL,
    otp_hash   VARCHAR(100) NOT NULL,          -- lưu bản mã hóa, không lưu OTP thô
    expires_at TIMESTAMP    NOT NULL,
    attempts   INT          NOT NULL DEFAULT 0,
    used       BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP    NOT NULL DEFAULT now()
);
CREATE INDEX ix_otp_email ON password_reset_otps(email, created_at DESC);