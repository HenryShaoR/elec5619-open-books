-- =====================================================================
-- V2 — Books
--
-- The split that carries this schema is edition vs copy:
--
--   book_edition  the work as published — one row per ISBN. Title,
--                 cover and description belong to everyone's copy.
--   book_copies   one physical second-hand book somebody listed. Its
--                 condition, its asking price and its owner are its own.
--
-- Without that split a marketplace has to either duplicate the blurb on
-- every listing or pretend every listing of the same book is one thing.
--
-- Not here yet, on purpose: orders, payments and the selling/transfer
-- tables. Only the book and account features are being built, and a
-- table with no code behind it is scaffolding the next reader has to
-- work out the status of.
-- =====================================================================


CREATE TABLE authors (
    author_id   BIGSERIAL     PRIMARY KEY,
    name        VARCHAR(100)  NOT NULL,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now()
);


-- ---------------------------------------------------------------------
-- book_edition — the work, not anybody's copy of it
--
-- edition_id rather than the ISBN as the key: a book without an ISBN
-- (self-published, or old enough to predate them) still has to be
-- listable, and a 13-character string is a poor thing to propagate into
-- every child table. isbn13 keeps its UNIQUE so the same edition cannot
-- be entered twice.
--
-- rating and rating_number are caches of what the reviews table already
-- holds. They exist so the browse grid can sort without aggregating on
-- every request; reviews stays the source of truth.
-- ---------------------------------------------------------------------
CREATE TABLE book_edition (
    edition_id     BIGSERIAL     PRIMARY KEY,
    isbn10         VARCHAR(10),
    isbn13         VARCHAR(13)   UNIQUE,
    title          VARCHAR(200)  NOT NULL,
    publish_date   TIMESTAMPTZ,
    publisher      JSONB,
    description    TEXT,
    cover_image    TEXT,
    page_number    INTEGER,
    price          NUMERIC(10, 2),
    book_type      VARCHAR(20),
    rating         NUMERIC(2, 1),
    rating_number  INTEGER       NOT NULL DEFAULT 0,
    url            TEXT,
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT ck_book_edition_rating CHECK (rating >= 0 AND rating <= 5),
    CONSTRAINT ck_book_edition_rating_number CHECK (rating_number >= 0)
);


-- ---------------------------------------------------------------------
-- book_authors — a book has several authors, an author several books
--
-- The composite key is the whole row: it states the relationship and
-- stops the same pairing being recorded twice, with no surrogate id that
-- would let a duplicate through.
-- ---------------------------------------------------------------------
CREATE TABLE book_authors (
    edition_id  BIGINT  NOT NULL REFERENCES book_edition (edition_id) ON DELETE CASCADE,
    author_id   BIGINT  NOT NULL REFERENCES authors (author_id)       ON DELETE CASCADE,

    PRIMARY KEY (edition_id, author_id)
);

-- The primary key already indexes edition -> authors. This covers the
-- other direction, for "everything by this author".
CREATE INDEX ix_book_authors_author ON book_authors (author_id);


-- ---------------------------------------------------------------------
-- book_copies — one listing: this person's copy of that edition
--
-- uploaded_by has no ON DELETE rule on purpose. users.status carries a
-- DELETED state, so accounts are retired rather than removed; if a row
-- is ever deleted for real, the default NO ACTION refuses while listings
-- still point at it instead of quietly taking them along.
-- ---------------------------------------------------------------------
CREATE TABLE book_copies (
    copy_id      BIGSERIAL      PRIMARY KEY,
    edition_id   BIGINT         NOT NULL REFERENCES book_edition (edition_id),
    uploaded_by  BIGINT         NOT NULL REFERENCES users (id),
    available    BOOLEAN        NOT NULL DEFAULT true,
    buy_price    NUMERIC(10, 2),
    rent_price   NUMERIC(10, 2),
    is_new       BOOLEAN        NOT NULL DEFAULT false,
    created_at   TIMESTAMPTZ    NOT NULL DEFAULT now(),

    CONSTRAINT ck_book_copies_buy_price  CHECK (buy_price  IS NULL OR buy_price  >= 0),
    CONSTRAINT ck_book_copies_rent_price CHECK (rent_price IS NULL OR rent_price >= 0)
);

CREATE INDEX ix_book_copies_edition  ON book_copies (edition_id);
CREATE INDEX ix_book_copies_uploader ON book_copies (uploaded_by);


-- ---------------------------------------------------------------------
-- reviews — one person's rating of one edition
--
-- (edition_id, user_id) as the key is what makes "one review per person
-- per book" a fact of the schema rather than something the service layer
-- has to remember to check. Re-reviewing is an UPDATE, not a second row.
--
-- Reviews attach to the edition, not the copy: the opinion is about the
-- book, not about whose second-hand copy you happened to buy.
-- ---------------------------------------------------------------------
CREATE TABLE reviews (
    edition_id  BIGINT        NOT NULL REFERENCES book_edition (edition_id) ON DELETE CASCADE,
    user_id     BIGINT        NOT NULL REFERENCES users (id)                ON DELETE CASCADE,
    rating      SMALLINT      NOT NULL,
    comment     VARCHAR(500),
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),

    PRIMARY KEY (edition_id, user_id),
    CONSTRAINT ck_reviews_rating CHECK (rating BETWEEN 1 AND 5)
);

CREATE INDEX ix_reviews_user ON reviews (user_id);
