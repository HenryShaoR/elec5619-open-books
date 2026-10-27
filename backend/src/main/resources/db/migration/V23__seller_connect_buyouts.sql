-- Existing approved listings are historical: never enqueue retroactive payments.
CREATE TABLE seller_connect_accounts (
    user_id BIGINT PRIMARY KEY REFERENCES users(id),
    request_id UUID NOT NULL UNIQUE,
    account_id VARCHAR(255) UNIQUE,
    ready BOOLEAN NOT NULL DEFAULT false,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (user_id, account_id)
);
ALTER TABLE sell_book_tickets ADD COLUMN resale_price NUMERIC(10,2) CHECK (resale_price >= 0);
ALTER TABLE sell_book_tickets ADD COLUMN rent_price NUMERIC(10,2) CHECK (rent_price >= 0);
CREATE TABLE seller_payments (
    id UUID PRIMARY KEY,
    ticket_id BIGINT NOT NULL UNIQUE REFERENCES sell_book_tickets(id),
    seller_id BIGINT NOT NULL REFERENCES users(id),
    destination_account VARCHAR(255) NOT NULL,
    amount_cents BIGINT NOT NULL CHECK (amount_cents > 0),
    currency VARCHAR(3) NOT NULL DEFAULT 'aud' CHECK (currency = 'aud'),
    stripe_transfer_id VARCHAR(255) UNIQUE,
    status VARCHAR(20) NOT NULL DEFAULT 'REQUESTED' CHECK (status IN ('REQUESTED','PROCESSING','SUCCEEDED','REVIEW')),
    attempts INTEGER NOT NULL DEFAULT 0,
    first_attempt_at TIMESTAMPTZ,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_error VARCHAR(500),
    FOREIGN KEY (seller_id, destination_account) REFERENCES seller_connect_accounts(user_id, account_id)
);
CREATE INDEX ix_seller_payments_recovery ON seller_payments(next_attempt_at)
    WHERE status IN ('REQUESTED','PROCESSING');
