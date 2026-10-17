-- Freeze the weekly rate for new loans. Historical loans can only use the
-- rate currently attached to their exact physical copy.
ALTER TABLE order_books ADD COLUMN borrow_rent_price NUMERIC(10, 2)
    CHECK (borrow_rent_price IS NULL OR borrow_rent_price >= 0);
UPDATE order_books ob SET borrow_rent_price = c.rent_price
FROM book_copies c WHERE c.copy_id = ob.book_id AND ob.transaction_mode = 'borrow';

-- A return and its partial refund are one durable operation per order/copy.
-- Keep this separate from full payment-recovery refunds.
CREATE TABLE book_returns (
    id UUID PRIMARY KEY,
    order_id BIGINT NOT NULL,
    book_id BIGINT NOT NULL,
    returned_by BIGINT NOT NULL REFERENCES users(id),
    borrowed_at TIMESTAMPTZ NOT NULL,
    returned_at TIMESTAMPTZ NOT NULL,
    book_price NUMERIC(10, 2) NOT NULL CHECK (book_price >= 0),
    rent_price NUMERIC(10, 2) NOT NULL CHECK (rent_price >= 0),
    borrowed_weeks BIGINT NOT NULL CHECK (borrowed_weeks >= 0),
    refund_cents BIGINT NOT NULL CHECK (refund_cents >= 0),
    currency VARCHAR(3) NOT NULL,
    stripe_charge_id VARCHAR(255),
    stripe_refund_id VARCHAR(255) UNIQUE,
    status VARCHAR(20) NOT NULL
        CHECK (status IN ('REQUESTED', 'PROCESSING', 'PENDING', 'SUCCEEDED', 'NO_REFUND', 'FAILED', 'REVIEW')),
    attempts INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_error VARCHAR(500),
    UNIQUE (order_id, book_id),
    FOREIGN KEY (book_id, order_id) REFERENCES order_books(book_id, order_id),
    CHECK (returned_at >= borrowed_at),
    CHECK (refund_cents <= book_price * 100),
    CHECK (refund_cents = 0 OR stripe_charge_id IS NOT NULL)
);
CREATE INDEX ix_book_return_refund_retry ON book_returns(next_attempt_at)
    WHERE status IN ('REQUESTED', 'PROCESSING', 'PENDING');
