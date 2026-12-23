-- Measures the statement query with and without the composite index, on 500,000 ledger rows.
-- One busy wallet owns 100,000 of them. Works only in pay_ledger_test, which the test suite wipes anyway.
USE pay_ledger_test;
SET SESSION cte_max_recursion_depth = 1000000;

DROP TABLE IF EXISTS bench_fk_only, bench_composite;
-- What MySQL gives you for free: an index on the foreign key column.
CREATE TABLE bench_fk_only (
    id            BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    wallet_id     BIGINT         NOT NULL,
    direction     VARCHAR(8)     NOT NULL,
    amount        DECIMAL(19, 2) NOT NULL,
    balance_after DECIMAL(19, 2) NOT NULL,
    created_at    DATETIME(6)    NOT NULL,
    INDEX ix_wallet (wallet_id)
);
-- What pay-ledger uses.
CREATE TABLE bench_composite LIKE bench_fk_only;
ALTER TABLE bench_composite DROP INDEX ix_wallet, ADD INDEX ix_wallet_created (wallet_id, created_at, id);

INSERT INTO bench_fk_only (wallet_id, direction, amount, balance_after, created_at)
WITH RECURSIVE seq (n) AS (SELECT 1 UNION ALL SELECT n + 1 FROM seq WHERE n < 500000)
SELECT IF(n % 5 = 0, 1, 2 + n % 1000), IF(n % 2 = 0, 'DEBIT', 'CREDIT'), 10 + n % 500, 1000,
       TIMESTAMP('2026-01-01') + INTERVAL n * 60 SECOND
FROM seq;
INSERT INTO bench_composite SELECT * FROM bench_fk_only;
ANALYZE TABLE bench_fk_only, bench_composite;

-- Warm the cache, then run each plan three times. Compare the median "actual time" on the "Limit" lines.
SELECT COUNT(*) INTO @warm FROM (SELECT * FROM bench_fk_only WHERE wallet_id = 1 ORDER BY created_at DESC, id DESC LIMIT 20) t;
SELECT COUNT(*) INTO @warm FROM (SELECT * FROM bench_composite WHERE wallet_id = 1 ORDER BY created_at DESC, id DESC LIMIT 20) t;

SELECT 'BEFORE: foreign key index only' AS plan;
EXPLAIN ANALYZE SELECT * FROM bench_fk_only WHERE wallet_id = 1 ORDER BY created_at DESC, id DESC LIMIT 20;
EXPLAIN ANALYZE SELECT * FROM bench_fk_only WHERE wallet_id = 1 ORDER BY created_at DESC, id DESC LIMIT 20;
EXPLAIN ANALYZE SELECT * FROM bench_fk_only WHERE wallet_id = 1 ORDER BY created_at DESC, id DESC LIMIT 20;
SELECT 'AFTER: composite index (wallet_id, created_at, id)' AS plan;
EXPLAIN ANALYZE SELECT * FROM bench_composite WHERE wallet_id = 1 ORDER BY created_at DESC, id DESC LIMIT 20;
EXPLAIN ANALYZE SELECT * FROM bench_composite WHERE wallet_id = 1 ORDER BY created_at DESC, id DESC LIMIT 20;
EXPLAIN ANALYZE SELECT * FROM bench_composite WHERE wallet_id = 1 ORDER BY created_at DESC, id DESC LIMIT 20;

DROP TABLE bench_fk_only, bench_composite;
