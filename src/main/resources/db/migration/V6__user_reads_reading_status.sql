-- =============================================================================
-- V6__user_reads_reading_status.sql
-- Agrega estado de lectura por usuario en user_reads:
--   TO_READ (por leer), READING (leyendo), READ (leido), ABANDONED (abandonado).
-- =============================================================================

ALTER TABLE user_reads
    ADD COLUMN IF NOT EXISTS reading_status VARCHAR(20) NOT NULL DEFAULT 'READ';

ALTER TABLE user_reads
    DROP CONSTRAINT IF EXISTS chk_user_reads_reading_status;

ALTER TABLE user_reads
    ADD CONSTRAINT chk_user_reads_reading_status
        CHECK (reading_status IN ('TO_READ', 'READING', 'READ', 'ABANDONED'));
