
ALTER TABLE orders
DROP CONSTRAINT IF EXISTS ck_orders_pay_method;

ALTER TABLE orders
ADD CONSTRAINT ck_orders_pay_method
CHECK (
    payment_method IN (
        'COD',
        'VNPAY',
        'BANK_TRANSFER'
    )
);
