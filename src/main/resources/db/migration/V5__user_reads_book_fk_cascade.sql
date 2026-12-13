-- =============================================================================
-- V5__user_reads_book_fk_cascade.sql
-- Permite eliminar libros del catalogo borrando en cascada sus lecturas
-- asociadas en user_reads.
-- =============================================================================

ALTER TABLE user_reads
    DROP CONSTRAINT IF EXISTS user_reads_book_id_fkey;

ALTER TABLE user_reads
    ADD CONSTRAINT user_reads_book_id_fkey
        FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE;
