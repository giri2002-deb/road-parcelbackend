-- Ensure role_id and traveler verification columns exist on users without dropping existing data
ALTER TABLE IF EXISTS users ADD COLUMN IF NOT EXISTS role_id BIGINT;
ALTER TABLE IF EXISTS users ADD COLUMN IF NOT EXISTS traveler_verified BOOLEAN DEFAULT FALSE;
ALTER TABLE IF EXISTS users ADD COLUMN IF NOT EXISTS traveler_verification_status VARCHAR(255) DEFAULT 'NOT_SUBMITTED';
