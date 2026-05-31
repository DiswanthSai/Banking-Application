CREATE DATABASE IF NOT EXISTS bank_db;
USE bank_db;

CREATE TABLE IF NOT EXISTS users (
    user_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(255),
    email VARCHAR(255),
    pin_hash VARCHAR(255),
    created_at DATETIME
);

CREATE TABLE IF NOT EXISTS accounts (
    account_number BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    account_type VARCHAR(50) NOT NULL,
    balance DECIMAL(15,2) DEFAULT 0.00,
    monthly_transaction_count INT DEFAULT 0,
    monthly_withdrawal_count INT DEFAULT 0,
    cumulative_balance DECIMAL(15,2) DEFAULT 0.00,
    days_counted INT DEFAULT 0,
    last_processed_month VARCHAR(7) NULL,
    created_at DATETIME,
    updated_at DATETIME,
    FOREIGN KEY (user_id) REFERENCES users(user_id)
);

CREATE INDEX idx_user_id ON accounts(user_id);

CREATE TABLE IF NOT EXISTS transactions (
    transaction_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_number BIGINT NOT NULL,
    transaction_type VARCHAR(50) NOT NULL,
    category VARCHAR(50),
    amount DECIMAL(15,2),
    balance_before DECIMAL(15,2),
    balance_after DECIMAL(15,2),
    status VARCHAR(50),
    failure_reason VARCHAR(255),
    timestamp DATETIME,
    reference_account_number BIGINT,
    FOREIGN KEY (account_number) REFERENCES accounts(account_number)
);

-- Monthly statements
CREATE TABLE IF NOT EXISTS monthly_statements (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_number BIGINT NOT NULL,
    month VARCHAR(7) NOT NULL,
    opening_balance DECIMAL(15,2) NOT NULL,
    closing_balance DECIMAL(15,2) NOT NULL,
    transactions_json TEXT,
    generated_at DATETIME,
    FOREIGN KEY (account_number) REFERENCES accounts(account_number),
    UNIQUE KEY uq_account_month (account_number, month)
);

CREATE INDEX idx_account ON transactions(account_number);
