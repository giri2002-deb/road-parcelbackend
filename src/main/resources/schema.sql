-- Ensure role_id column exists on users without dropping existing data
ALTER TABLE IF EXISTS users ADD COLUMN IF NOT EXISTS role_id BIGINT;
