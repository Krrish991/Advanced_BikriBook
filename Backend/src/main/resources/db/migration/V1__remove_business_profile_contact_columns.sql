-- Removes only the obsolete Business Profile contact columns.
-- Existing business_profiles rows, IDs, names, owners, and user links are preserved.
ALTER TABLE IF EXISTS business_profiles
    DROP COLUMN IF EXISTS phone_number,
    DROP COLUMN IF EXISTS address;
