-- V2: Reconcile duplicate accounting accounts caused by leading whitespace in account_code
--
-- Target database: rice_mill_db (MySQL 8.0.46)
-- Status: PREPARED ONLY. Do NOT execute until explicit approval.
--
-- Safety notes:
--   * Take a logical backup (mysqldump) of rice_mill_db before applying.
--   * Stop the application during the change to avoid concurrent writes.
--   * MySQL commits DDL implicitly, so a failure while creating the index
--     leaves the data changes already committed. The rollback SQL at the
--     bottom of this file is manual and must be run by an operator.
--   * Functional unique index syntax requires MySQL 8.0.13 or newer.
-- This migration is non-destructive: it never deletes rows and never changes
-- opening_balance or current_balance. Journal-entry references are untouched.
--
-- Root cause (from read-only investigation):
--   * accounts.id 1..5 store account_code with a leading space
--     (' CASH-001', ' BANK-001', ' INC-001', ' EXP-001', ' EQ-001').
--   * CoreAccountSeeder's old exact-match lookup missed ' CASH-001', so it
--     inserted a second row (id 8, code 'CASH-001', zero balances, no refs).
--   * Only CASH-001 has a true duplicate after TRIM(); the other four have a
--     spacing defect but no duplicate row.
--
-- Strategy:
--   1. Rename the zero-balance, unreferenced duplicate (id 8) to a unique
--      archived code and mark it inactive (no row is deleted).
--   2. Normalize every remaining account_code by trimming whitespace.
--   3. Add a functional UNIQUE index on TRIM(account_code) so two codes that
--      differ only by surrounding whitespace can never coexist again.

-- ============================================================
-- PRE-MIGRATION VERIFICATION (run and review before applying)
-- ============================================================
-- Expected: only one trimmed-code group with count > 1 (CASH-001, ids 1 and 8).
SELECT TRIM(account_code) AS trimmed_code, COUNT(*) AS cnt,
       GROUP_CONCAT(id ORDER BY id) AS ids
FROM accounts
GROUP BY TRIM(account_code)
HAVING COUNT(*) > 1;

-- Expected balances/refs before change:
SELECT id, CONCAT('[', account_code, ']') AS stored_code, HEX(account_code) AS hex_code,
       account_name, account_type, opening_balance, current_balance, is_active
FROM accounts ORDER BY id;

SELECT account_id, COUNT(*) AS journal_line_count
FROM journal_entry_lines GROUP BY account_id ORDER BY account_id;

SELECT account_id, COUNT(*) AS txn_count, SUM(amount) AS txn_total
FROM financial_transactions GROUP BY account_id ORDER BY account_id;

-- Precondition (manual): STOP and reconcile first if either query returns rows:
--   (a) trimmed-code duplicates other than the known CASH-001 pair (ids 1, 8):
SELECT TRIM(account_code) AS trimmed_code, COUNT(*) AS cnt,
       GROUP_CONCAT(id ORDER BY id) AS ids
FROM accounts
GROUP BY TRIM(account_code)
HAVING COUNT(*) > 1
   AND NOT (MIN(TRIM(account_code)) = 'CASH-001' AND GROUP_CONCAT(id ORDER BY id) = '1,8');
--   (b) id 8 exists but is not in the expected pre-migration state:
SELECT id, account_code, is_active, opening_balance, current_balance
FROM accounts
WHERE id = 8
  AND NOT (account_code = 'CASH-001' AND is_active = TRUE
           AND opening_balance = 0.00 AND current_balance = 0.00);
-- Final safety guard: the CREATE UNIQUE INDEX step fails if any trimmed-code
-- duplicate remains, preventing a silent bad state (data changes are already
-- committed by then because DDL commits implicitly).

-- ============================================================
-- AUTOMATIC PRECONDITION VALIDATION (stored procedure; DDL, implicit commit)
-- Runs before any data change. Aborts the script on an unexpected state.
-- ============================================================
DROP PROCEDURE IF EXISTS sp_v2_reconcile_preconditions;

DELIMITER //
CREATE PROCEDURE sp_v2_reconcile_preconditions()
BEGIN
    -- Unexpected trimmed-code duplicates (anything other than the known pair).
    IF EXISTS (
        SELECT 1
        FROM accounts
        GROUP BY TRIM(account_code)
        HAVING COUNT(*) > 1
           AND NOT (MIN(TRIM(account_code)) = 'CASH-001'
                    AND GROUP_CONCAT(id ORDER BY id) = '1,8')
    ) THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'V2 precondition failed: unexpected trimmed-code duplicate';
    END IF;

    -- id 8 must be in either the pre-migration or the already-migrated state.
    IF EXISTS (
        SELECT 1
        FROM accounts
        WHERE id = 8
          AND NOT (
                (account_code = 'CASH-001' AND is_active = TRUE
                 AND opening_balance = 0.00 AND current_balance = 0.00)
             OR (account_code = 'CASH-001-DUP-8' AND is_active = FALSE
                 AND opening_balance = 0.00 AND current_balance = 0.00)
          )
    ) THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'V2 precondition failed: unexpected state for account id 8';
    END IF;
END //
DELIMITER ;

CALL sp_v2_reconcile_preconditions();
DROP PROCEDURE IF EXISTS sp_v2_reconcile_preconditions;

-- ============================================================
-- DATA CHANGES (transactional)
-- ============================================================
START TRANSACTION;

-- Step 1: archive the unreferenced, zero-balance duplicate CASH-001 (id 8).
-- Idempotent: only acts while id 8 still carries the unspaced code.
UPDATE accounts
SET account_code = 'CASH-001-DUP-8',
    is_active     = FALSE,
    updated_at    = NOW(6)
WHERE id = 8
  AND account_code = 'CASH-001';

-- Step 2: normalize all remaining account codes by trimming whitespace.
-- Idempotent: rows already trimmed are skipped. Balances are not touched.
UPDATE accounts
SET account_code = TRIM(account_code),
    updated_at    = NOW(6)
WHERE account_code <> TRIM(account_code);

COMMIT;

-- ============================================================
-- SCHEMA GUARD (DDL; implicit commit, run after data changes)
-- ============================================================
-- Prevents future duplicate codes that differ only by surrounding whitespace.
-- Idempotent: skipped if the index already exists.
SET @idx_exists := (
    SELECT COUNT(*)
    FROM INFORMATION_SCHEMA.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME   = 'accounts'
      AND INDEX_NAME   = 'ux_accounts_code_trimmed'
);

SET @sql := IF(@idx_exists = 0,
    'CREATE UNIQUE INDEX ux_accounts_code_trimmed ON accounts ((TRIM(account_code)))',
    'SELECT 1'
);

PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ============================================================
-- POST-MIGRATION VERIFICATION (run after applying)
-- ============================================================
-- Expected: empty result set (no trimmed-code duplicates).
SELECT TRIM(account_code) AS trimmed_code, COUNT(*) AS cnt,
       GROUP_CONCAT(id ORDER BY id) AS ids
FROM accounts
GROUP BY TRIM(account_code)
HAVING COUNT(*) > 1;

-- Expected: ids 1..5 now have unspaced codes; id 8 is archived and inactive.
SELECT id, CONCAT('[', account_code, ']') AS stored_code, HEX(account_code) AS hex_code,
       account_name, account_type, opening_balance, current_balance, is_active
FROM accounts ORDER BY id;

-- Expected: journal references unchanged (id 1 = 3 lines, id 3 = 1 line).
SELECT account_id, COUNT(*) AS journal_line_count
FROM journal_entry_lines GROUP BY account_id ORDER BY account_id;

-- Expected: financial transactions unchanged (id 1 = 3 rows, total 25600.00).
SELECT account_id, COUNT(*) AS txn_count, SUM(amount) AS txn_total
FROM financial_transactions GROUP BY account_id ORDER BY account_id;

-- Expected: balances of original accounts preserved.
SELECT id, opening_balance, current_balance
FROM accounts WHERE id IN (1, 2, 3, 4, 5) ORDER BY id;

-- Expected: functional unique index present.
SELECT INDEX_NAME, NON_UNIQUE, INDEX_TYPE
FROM INFORMATION_SCHEMA.STATISTICS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME   = 'accounts'
  AND INDEX_NAME   = 'ux_accounts_code_trimmed';

-- ============================================================
-- ROLLBACK (manual; only if reverting the change)
-- ============================================================
-- Order matters: the existing exact UNIQUE index on account_code forbids two
-- rows with the same code. Drop the functional index and free the normalized
-- code on id 1 before restoring id 8 to 'CASH-001'.
--
-- Step R1: drop the functional unique index first.
-- DROP INDEX ux_accounts_code_trimmed ON accounts;
--
-- Step R2: re-introduce the leading space on the five original codes.
-- UPDATE accounts
-- SET account_code = CONCAT(' ', account_code),
--     updated_at    = NOW(6)
-- WHERE id IN (1, 2, 3, 4, 5)
--   AND account_code IN ('CASH-001', 'BANK-001', 'INC-001', 'EXP-001', 'EQ-001');
--
-- Step R3: only now restore the duplicate row to 'CASH-001' and reactivate it.
-- UPDATE accounts
-- SET account_code = 'CASH-001',
--     is_active     = TRUE,
--     updated_at    = NOW(6)
-- WHERE id = 8
--   AND account_code = 'CASH-001-DUP-8';
--
-- Rollback preconditions (verify before running):
--   * The functional index must be dropped first (R1).
--   * id 1 must have been re-spaced (R2) before id 8 returns to 'CASH-001'.
--   * Do not run R3 if id 1 still holds 'CASH-001'.
-- Note: rollback restores the original defect; only use it to revert the migration.
-- Balances and journal references are never touched by either direction.