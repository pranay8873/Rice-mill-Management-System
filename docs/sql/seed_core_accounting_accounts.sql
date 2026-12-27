-- Idempotent seed migration: Ensure core Chart of Accounts rows exist.
-- Safe to run multiple times against existing dev/prod databases:
--   - Only inserts rows whose account_code does not already exist.
--   - Never modifies, reactivates, overwrites, or deletes existing accounts,
--     opening/current balances, or journal entries.

INSERT INTO accounts (
    account_code, account_name, account_type, description,
    opening_balance, current_balance, is_active, created_at, updated_at, version
)
SELECT 'INV-001', 'Inventory', 'ASSET',
       'Paddy and finished goods inventory control account',
       0.00, 0.00, TRUE, NOW(6), NOW(6), 0
WHERE NOT EXISTS (SELECT 1 FROM accounts WHERE TRIM(account_code) = 'INV-001');

INSERT INTO accounts (
    account_code, account_name, account_type, description,
    opening_balance, current_balance, is_active, created_at, updated_at, version
)
SELECT 'AP-001', 'Accounts Payable', 'LIABILITY',
       'Farmer payables control account for paddy procurement',
       0.00, 0.00, TRUE, NOW(6), NOW(6), 0
WHERE NOT EXISTS (SELECT 1 FROM accounts WHERE TRIM(account_code) = 'AP-001');

INSERT INTO accounts (
    account_code, account_name, account_type, description,
    opening_balance, current_balance, is_active, created_at, updated_at, version
)
SELECT 'CASH-001', 'Cash on Hand', 'ASSET',
       'Primary cash account for procurement payments and sales receipts',
       0.00, 0.00, TRUE, NOW(6), NOW(6), 0
WHERE NOT EXISTS (SELECT 1 FROM accounts WHERE TRIM(account_code) = 'CASH-001');

INSERT INTO accounts (
    account_code, account_name, account_type, description,
    opening_balance, current_balance, is_active, created_at, updated_at, version
)
SELECT 'AR-001', 'Accounts Receivable', 'ASSET',
       'Customer receivables control account for confirmed sales',
       0.00, 0.00, TRUE, NOW(6), NOW(6), 0
WHERE NOT EXISTS (SELECT 1 FROM accounts WHERE TRIM(account_code) = 'AR-001');

INSERT INTO accounts (
    account_code, account_name, account_type, description,
    opening_balance, current_balance, is_active, created_at, updated_at, version
)
SELECT 'REV-001', 'Sales Revenue', 'INCOME',
       'Revenue account credited on sales order confirmation',
       0.00, 0.00, TRUE, NOW(6), NOW(6), 0
WHERE NOT EXISTS (SELECT 1 FROM accounts WHERE TRIM(account_code) = 'REV-001');

INSERT INTO accounts (
    account_code, account_name, account_type, description,
    opening_balance, current_balance, is_active, created_at, updated_at, version
)
SELECT 'ADV-001', 'Customer Advances', 'LIABILITY',
       'Customer prepayment liability for draft sales orders',
       0.00, 0.00, TRUE, NOW(6), NOW(6), 0
WHERE NOT EXISTS (SELECT 1 FROM accounts WHERE TRIM(account_code) = 'ADV-001');
