-- Existing sales predate payment tracking, so leave their mode unknown.
-- New records are validated by the API and the constraint permits only the supported values.
ALTER TABLE IF EXISTS sales
    ADD COLUMN IF NOT EXISTS payment_mode VARCHAR(16);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'sales_payment_mode_check'
    ) THEN
        ALTER TABLE sales
            ADD CONSTRAINT sales_payment_mode_check
            CHECK (payment_mode IS NULL OR payment_mode IN ('CASH', 'ONLINE'));
    END IF;
END $$;
