-- Run once as the MySQL root user. Creates the app and test databases and a
-- least-privilege user for local development only.
CREATE DATABASE IF NOT EXISTS pay_ledger      CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS pay_ledger_test CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE USER IF NOT EXISTS 'payledger'@'localhost' IDENTIFIED BY 'payledger_local';
GRANT ALL PRIVILEGES ON pay_ledger.*      TO 'payledger'@'localhost';
GRANT ALL PRIVILEGES ON pay_ledger_test.* TO 'payledger'@'localhost';
FLUSH PRIVILEGES;
