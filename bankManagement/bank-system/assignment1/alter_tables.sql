ALTER TABLE accounts ADD COLUMN IF NOT EXISTS cumulative_balance DECIMAL(15,2) DEFAULT 0.00;
ALTER TABLE accounts ADD COLUMN days_counted INT DEFAULT 0;
ALTER TABLE accounts ADD COLUMN last_processed_month VARCHAR(7) NULL;

-- Remove PIN feature
ALTER TABLE users DROP COLUMN pin_hash;
SHOW COLUMNS FROM accounts LIKE 'cumulative_balance';
SHOW COLUMNS FROM accounts LIKE 'days_counted';
SHOW COLUMNS FROM accounts LIKE 'last_processed_month';
