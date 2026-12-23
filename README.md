# PayLedger

[![CI](https://github.com/anazzm/pay-ledger/actions/workflows/ci.yml/badge.svg)](https://github.com/anazzm/pay-ledger/actions/workflows/ci.yml)

A digital wallet that moves money without losing, duplicating or overdrawing it, even when requests are retried or
arrive at the same time. Every transfer is recorded twice, in a double-entry ledger that can be checked at any moment.

Java 17, Spring Boot 4.1, Spring Security, JPA/Hibernate, MySQL 8, Flyway, React 19.

![A customer's passbook with balance, wallet number and statement](docs/screenshots/passbook.jpg)

## What it does

| Role | Can do |
|---|---|
| `USER` | Register, see their wallet and statement, check a recipient's name, send money |
| `SUPPORT` | Look up accounts, transfers, the audit log and the ledger check. Cannot change anything |
| `ADMIN` | Everything support can, plus deposit, reverse a transfer, freeze a wallet, change a role |

## The problems it solves

| Problem | Solution | Proof |
|---|---|---|
| Two payments spend the same balance | `SELECT ... FOR UPDATE` on both wallets before reading a balance | 40 simultaneous payments of ₹10 from a ₹100 wallet: exactly 10 succeed |
| A pays B while B pays A, and both wait forever | Locks are always taken in wallet id order | 200 opposing payments on 16 threads finish with no failures |
| A retry after a timeout pays twice | A unique `Idempotency-Key` per user, claimed in the same transaction as the payment | 16 simultaneous copies of one payment move money once |
| A stored balance drifts from its history | Each transfer writes one debit and one credit, and all balances add up to zero | `GET /api/v1/admin/ledger/integrity` checks every wallet |
| A stolen refresh token | Tokens work once. Reusing an old one ends all of that user's sessions | `AuthIT`, `RefreshTokenServiceTest` |

The concurrency tests were checked by breaking the code on purpose. Removing the row locks,
the lock ordering or the unique key each makes them fail.

## How it fits together

```mermaid
flowchart LR
    UI[React app] -->|JWT| SEC[Spring Security<br/>roles and tokens]
    SEC --> API[REST controllers]
    API --> TS[TransferService<br/>replay and retry]
    TS --> TX[TransferExecutor<br/>one transaction]
    TX --> W[(wallets)]
    TX --> L[(ledger_entries)]
    TX --> I[(idempotency_records)]
    TX --> A[(audit_log)]
```

`TransferExecutor` does all the work of a transfer in one transaction. `TransferService` sits outside it, because a
retry needs a fresh transaction.

## Decisions and trade-offs

- **Pessimistic locks, not optimistic.** Popular wallets are contended, and optimistic locking would turn that into
  repeated failures. The cost is that transfers on one wallet run one at a time.
- **The treasury wallet is a bottleneck for deposits.** Every deposit locks it. That is fine here; a busier system
  would split it into several.
- **Access tokens last 15 minutes and cannot be revoked.** A changed role takes effect within that time. The refresh
  token is an `HttpOnly`, `SameSite=Strict` cookie, and only its hash is stored.
- **A failed payment does not use up its key.** The client can add money and retry with the same key.
- **Page numbers, not cursors.** Simple to use, but very deep pages get slower.

## Run it

You need JDK 17, Node.js 24 and MySQL 8. Maven is downloaded by the included wrapper. In PowerShell:

```powershell
# 1. Create the databases (asks for your MySQL root password)
& "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -u root -p -e "source db/setup.sql"

# 2. Build the frontend
npm --prefix frontend ci
npm --prefix frontend run build

# 3. Start everything on http://localhost:8080
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local,demo"
```

| Demo account | Password |
|---|---|
| `asha@payledger.test`, `ravi@payledger.test` | `Demo@12345` |
| `admin@payledger.test`, `support@payledger.test` | `Staff@12345` |

These work only on your own machine. The API documentation is at <http://localhost:8080/swagger-ui.html>.

## API

| Method and path | Role | Notes |
|---|---|---|
| `POST /api/v1/auth/register`, `/login`, `/refresh`, `/logout` | Anyone | |
| `GET /api/v1/users/me` | Signed in | |
| `GET /api/v1/wallets/me` | Signed in | |
| `GET /api/v1/wallets/me/entries` | Signed in | `direction`, `from`, `to`, `page`, `size` |
| `GET /api/v1/wallets/{number}/recipient` | Signed in | Shortened name only |
| `POST /api/v1/transfers` | Signed in | Needs an `Idempotency-Key` header |
| `GET /api/v1/transfers/{reference}` | Its parties, staff | Anyone else gets 404 |
| `GET /api/v1/admin/users`, `/transfers`, `/audit-log`, `/ledger/integrity` | Support, admin | |
| `POST /api/v1/admin/deposits` | Admin | Needs an `Idempotency-Key` header |
| `POST /api/v1/admin/transfers/{reference}/reversal` | Admin | |
| `PATCH /api/v1/admin/wallets/{number}/status` | Admin | |
| `PATCH /api/v1/admin/users/{id}/role` | Admin | |

Every error has the same shape (RFC 9457), with a stable `code` for programs and a `requestId` that matches the logs:

```json
{
  "status": 422,
  "title": "Unprocessable Content",
  "detail": "The wallet balance is too low for this amount.",
  "code": "INSUFFICIENT_FUNDS",
  "requestId": "0b0f7f0e-6c0e-4a55-9d0f-3f6c1f1f6f0a"
}
```

## Tests

```powershell
.\mvnw.cmd verify            # 24 unit and 58 integration tests, then the coverage gate
npm --prefix frontend test   # 8 frontend tests
```

The integration tests run the whole application against a real MySQL, not an in-memory substitute, because row locks
and unique indexes are exactly what needs testing. They rebuild `pay_ledger_test` on every run. The coverage report is
written to `target/site/jacoco/index.html`, and the build fails below 85% line coverage.

## Performance

Measured in December 2026 on a laptop (Ryzen 7 7735HS, 16 GB RAM, Windows 11, MySQL 8.0), with the client, server and
database all on it. Your numbers will differ.

| Measurement | Result | Command |
|---|---|---|
| Newest 20 of 100,000 statement rows, foreign key index only | 186 ms | `scripts/index-benchmark.sql` |
| The same query with the composite index | 2.5 ms | `scripts/index-benchmark.sql` |
| Transfers with 20 concurrent clients | 429 per second, p95 73 ms | `node scripts/load-test.mjs` |

The index `(wallet_id, created_at, id)` returns rows already sorted, so MySQL reads 20 of them instead of reading and
sorting 100,000. Counting the total for the page numbers still reads that wallet's whole index range.

## Staff view

![Staff list of accounts with deposit and freeze actions](docs/screenshots/accounts.jpg)
![Audit log with the ledger check](docs/screenshots/audit-log.jpg)

## Deploying

[docs/DEPLOYMENT.md](docs/DEPLOYMENT.md) covers a free setup on Render and TiDB Cloud.

## Not included

No real money or bank connection, email verification, password reset or login rate limiting. A production wallet would
need all of them.
