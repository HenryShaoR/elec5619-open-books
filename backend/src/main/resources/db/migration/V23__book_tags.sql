-- =====================================================================
-- V23 — Book Tags
--
-- Collection table storing genre and thematic tags for each book edition.
-- Predefined tags are managed in code as the BookTag Java enum.
-- =====================================================================

CREATE TABLE book_tags (
    edition_id   BIGINT       NOT NULL REFERENCES book_edition (edition_id) ON DELETE CASCADE,
    tag          VARCHAR(50)  NOT NULL,

    PRIMARY KEY (edition_id, tag)
);

CREATE INDEX ix_book_tags_tag ON book_tags (tag);

