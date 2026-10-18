CREATE TABLE ebook_assets (
    edition_id BIGINT PRIMARY KEY REFERENCES book_edition (edition_id) ON DELETE CASCADE,
    object_key VARCHAR(255) NOT NULL UNIQUE,
    buy_price NUMERIC(10, 2),
    rent_price NUMERIC(10, 2),
    available BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_ebook_buy_price CHECK (buy_price IS NULL OR buy_price >= 0),
    CONSTRAINT ck_ebook_rent_price CHECK (rent_price IS NULL OR rent_price >= 0),
    CONSTRAINT ck_ebook_has_price CHECK (buy_price IS NOT NULL OR rent_price IS NOT NULL)
);
