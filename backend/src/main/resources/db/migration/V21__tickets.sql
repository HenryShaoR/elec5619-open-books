CREATE TABLE tickets (
    id BIGSERIAL PRIMARY KEY,
    requester_id BIGINT NOT NULL REFERENCES users(id),
    type VARCHAR(20) NOT NULL CHECK (type IN ('RETURN', 'REFUND', 'SELL', 'GENERAL')),
    subject VARCHAR(200) NOT NULL DEFAULT '',
    description TEXT NOT NULL DEFAULT '',
    state VARCHAR(20) NOT NULL DEFAULT 'DRAFT' CHECK (state IN ('DRAFT', 'OPEN', 'CLOSED')),
    resolution VARCHAR(20) CHECK (resolution IN ('APPROVED', 'REJECTED', 'CANCELLED', 'RESOLVED')),
    admin_note TEXT,
    resolved_by BIGINT REFERENCES users(id),
    order_id BIGINT,
    book_copy_id BIGINT,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    submitted_at TIMESTAMPTZ,
    closed_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    FOREIGN KEY (book_copy_id, order_id) REFERENCES order_books(book_id, order_id),
    CHECK ((type IN ('RETURN', 'REFUND') AND order_id IS NOT NULL AND book_copy_id IS NOT NULL)
        OR (type IN ('SELL', 'GENERAL') AND order_id IS NULL AND book_copy_id IS NULL)),
    CHECK ((state = 'CLOSED' AND resolution IS NOT NULL AND closed_at IS NOT NULL)
        OR (state <> 'CLOSED' AND resolution IS NULL AND closed_at IS NULL))
);
CREATE INDEX ix_tickets_owner ON tickets(requester_id, updated_at DESC);
CREATE INDEX ix_tickets_admin ON tickets(type, state, updated_at DESC);
CREATE UNIQUE INDEX ux_ticket_active_item ON tickets(type, order_id, book_copy_id)
    WHERE state IN ('DRAFT', 'OPEN') AND order_id IS NOT NULL;

CREATE TABLE book_return_tickets (
    id BIGINT PRIMARY KEY REFERENCES tickets(id),
    return_id UUID UNIQUE REFERENCES book_returns(id)
);
CREATE TABLE book_refund_tickets (
    id BIGINT PRIMARY KEY REFERENCES tickets(id),
    expected_amount NUMERIC(10, 2) CHECK (expected_amount >= 0),
    approved_amount NUMERIC(10, 2) CHECK (approved_amount >= 0),
    refund_id UUID UNIQUE
);
CREATE TABLE sell_book_tickets (
    id BIGINT PRIMARY KEY REFERENCES tickets(id),
    isbn VARCHAR(13),
    price NUMERIC(10, 2) CHECK (price > 0),
    listing_id BIGINT UNIQUE REFERENCES book_copies(copy_id)
);
CREATE TABLE general_tickets (id BIGINT PRIMARY KEY REFERENCES tickets(id));

-- Purchased-copy refunds have their own queue; legacy return refunds remain intact.
CREATE TABLE ticket_refunds (
    id UUID PRIMARY KEY,
    ticket_id BIGINT NOT NULL UNIQUE REFERENCES book_refund_tickets(id),
    order_id BIGINT NOT NULL,
    book_id BIGINT NOT NULL,
    refund_cents BIGINT NOT NULL CHECK (refund_cents > 0),
    currency VARCHAR(3) NOT NULL,
    stripe_charge_id VARCHAR(255) NOT NULL,
    stripe_refund_id VARCHAR(255) UNIQUE,
    status VARCHAR(20) NOT NULL DEFAULT 'REQUESTED'
        CHECK (status IN ('REQUESTED', 'PROCESSING', 'PENDING', 'SUCCEEDED', 'FAILED', 'REVIEW')),
    attempts INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_error VARCHAR(500),
    FOREIGN KEY (book_id, order_id) REFERENCES order_books(book_id, order_id)
);
ALTER TABLE book_refund_tickets ADD CONSTRAINT fk_ticket_refund FOREIGN KEY (refund_id) REFERENCES ticket_refunds(id);
CREATE INDEX ix_ticket_refunds_order ON ticket_refunds(order_id, book_id);
CREATE INDEX ix_ticket_refunds_retry ON ticket_refunds(next_attempt_at)
    WHERE status IN ('REQUESTED', 'PROCESSING', 'PENDING');
