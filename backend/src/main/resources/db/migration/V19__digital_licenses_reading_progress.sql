ALTER TABLE user_digital_licenses
    ADD COLUMN IF NOT EXISTS last_location TEXT,
    ADD COLUMN IF NOT EXISTS last_read_at TIMESTAMPTZ;

