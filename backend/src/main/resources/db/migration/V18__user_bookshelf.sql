-- Dedicated bookshelf table recording books a user has purchased or borrowed.
CREATE TABLE user_bookshelf (
    user_id BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    edition_id BIGINT NOT NULL REFERENCES book_edition (edition_id) ON DELETE CASCADE,
    added_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, edition_id)
);

CREATE INDEX ix_user_bookshelf_user ON user_bookshelf (user_id);
CREATE INDEX ix_user_bookshelf_edition ON user_bookshelf (edition_id);

-- Backfill physical books purchased or borrowed from existing completed/paid orders
INSERT INTO user_bookshelf (user_id, edition_id, added_at)
SELECT DISTINCT o.user_id, c.edition_id, COALESCE(o.created_time, now())
FROM order_books ob
JOIN orders o ON o.order_id = ob.order_id
JOIN book_copies c ON c.copy_id = ob.book_id
WHERE o.order_status IN ('PAID', 'COMPLETED')
ON CONFLICT (user_id, edition_id) DO NOTHING;

-- Backfill digital books (eBooks) from existing completed/paid orders
INSERT INTO user_bookshelf (user_id, edition_id, added_at)
SELECT DISTINCT o.user_id, odi.edition_id, COALESCE(o.created_time, now())
FROM order_digital_items odi
JOIN orders o ON o.order_id = odi.order_id
WHERE o.order_status IN ('PAID', 'COMPLETED')
ON CONFLICT (user_id, edition_id) DO NOTHING;

-- Backfill active digital licenses (in case any exist without order_digital_items)
INSERT INTO user_bookshelf (user_id, edition_id, added_at)
SELECT DISTINCT udl.user_id, udl.edition_id, COALESCE(udl.granted_at, now())
FROM user_digital_licenses udl
WHERE udl.status = 'ACTIVE'
ON CONFLICT (user_id, edition_id) DO NOTHING;
