-- Drop shipping_cents as delivery is discontinued and orders are Click & Collect only
ALTER TABLE orders DROP COLUMN IF EXISTS shipping_cents;

