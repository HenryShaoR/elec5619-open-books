CREATE TABLE purchases (
    purchase_id     BIGSERIAL      PRIMARY KEY,
    buyer_id        BIGINT         NOT NULL REFERENCES users (id),
    copy_id         BIGINT         NOT NULL REFERENCES book_copies (copy_id),
    purchase_date   TIMESTAMPTZ    NOT NULL DEFAULT now(),
    payment_amount  NUMERIC(10, 2) NOT NULL,
    order_status    VARCHAR(20)    NOT NULL
        CHECK (order_status IN ('PENDING', 'PAID', 'COMPLETED', 'CANCELLED'))
);

CREATE INDEX ix_purchases_buyer ON purchases (buyer_id);