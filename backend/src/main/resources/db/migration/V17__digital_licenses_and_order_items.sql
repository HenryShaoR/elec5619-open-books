-- Extensible digital licenses: stores active/revoked user ownership for digital editions (eBooks, audiobooks, etc.)
CREATE TABLE user_digital_licenses (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    edition_id BIGINT NOT NULL REFERENCES book_edition(edition_id),
    order_id BIGINT REFERENCES orders(order_id),
    format VARCHAR(20) NOT NULL DEFAULT 'EBOOK',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    granted_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_user_edition_license UNIQUE (user_id, edition_id),
    CONSTRAINT ck_digital_license_status CHECK (status IN ('ACTIVE', 'REVOKED'))
);

CREATE INDEX ix_user_digital_licenses_user ON user_digital_licenses(user_id);
CREATE INDEX ix_user_digital_licenses_order ON user_digital_licenses(order_id);

-- Snapshot of digital purchase line items in an order
CREATE TABLE order_digital_items (
    id BIGSERIAL PRIMARY KEY,
    order_id BIGINT NOT NULL REFERENCES orders(order_id) ON DELETE CASCADE,
    edition_id BIGINT NOT NULL REFERENCES book_edition(edition_id),
    actual_price NUMERIC(10, 2) NOT NULL,
    format VARCHAR(20) NOT NULL DEFAULT 'EBOOK',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_order_digital_edition UNIQUE (order_id, edition_id)
);

CREATE INDEX ix_order_digital_items_order ON order_digital_items(order_id);
