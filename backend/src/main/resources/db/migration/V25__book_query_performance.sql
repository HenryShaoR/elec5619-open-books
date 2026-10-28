-- =====================================================================
-- V25 — Book catalogue query performance
--
-- The browse page and book detail page read availability counts and search
-- by title/author. These indexes keep those queries off sequential scans as
-- the catalogue grows. pg_trgm is installed by Supabase in its own schema,
-- so the trigram indexes are created dynamically against that schema.
-- =====================================================================

CREATE INDEX IF NOT EXISTS ix_book_copies_edition_status
    ON book_copies (edition_id, status)
    INCLUDE (is_new, buy_price, rent_price, uploaded_by);

CREATE INDEX IF NOT EXISTS ix_book_edition_created_at
    ON book_edition (created_at DESC);

CREATE INDEX IF NOT EXISTS ix_book_edition_rating_sort
    ON book_edition (rating DESC NULLS LAST, rating_number DESC NULLS LAST, edition_id DESC);

CREATE EXTENSION IF NOT EXISTS pg_trgm;

DO $$
DECLARE
    trgm_schema text;
BEGIN
    SELECT n.nspname
      INTO trgm_schema
      FROM pg_extension e
      JOIN pg_namespace n ON n.oid = e.extnamespace
     WHERE e.extname = 'pg_trgm';

    IF trgm_schema IS NULL THEN
        RAISE EXCEPTION 'pg_trgm extension is not available';
    END IF;

    EXECUTE format(
        'CREATE INDEX IF NOT EXISTS ix_book_edition_title_trgm ON book_edition USING gin (lower(title) %I.gin_trgm_ops)',
        trgm_schema);
    EXECUTE format(
        'CREATE INDEX IF NOT EXISTS ix_book_edition_isbn_trgm ON book_edition USING gin (isbn13 %I.gin_trgm_ops)',
        trgm_schema);
    EXECUTE format(
        'CREATE INDEX IF NOT EXISTS ix_authors_name_trgm ON authors USING gin (lower(name) %I.gin_trgm_ops)',
        trgm_schema);
END
$$;
