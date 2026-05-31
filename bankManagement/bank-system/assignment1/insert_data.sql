-- Commands to run in terminal to connect to MySQL:
-- 1. Open a new terminal.
-- 2. Run: mysql -u root -p
-- 3. Enter your password (or press Enter if no password).
-- 4. Copy and paste the queries below.

USE bank_db;

-- Insert statements for User entity
INSERT INTO users (name, email, created_at) VALUES ('Alice Smith', 'alice@example.com', NOW());
INSERT INTO users (name, email, created_at) VALUES ('Bob Jones', 'bob@example.com', NOW());
INSERT INTO users (name, email, created_at) VALUES ('Charlie Brown', 'charlie@example.com', NOW());

-- Insert statements for Account entity (Assume User IDs are 1, 2, 3)
INSERT INTO accounts (user_id, account_type, balance, monthly_transaction_count, monthly_withdrawal_count, created_at)
VALUES (1, 'CHECKING', 1000.00, 0, 0, NOW());

INSERT INTO accounts (user_id, account_type, balance, monthly_transaction_count, monthly_withdrawal_count, created_at)
VALUES (2, 'SAVINGS', 5000.00, 0, 0, NOW());
