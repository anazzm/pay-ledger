// Sends concurrent transfers to a locally running pay-ledger and reports latency and throughput.
// Then it asks the server whether the books still balance.
//
//   node scripts/load-test.mjs [seconds] [concurrency]
//
// Needs the app running with the "local,demo" profiles.
const BASE = process.env.BASE_URL ?? 'http://localhost:8080';
const SECONDS = Number(process.argv[2] ?? 20);
const CONCURRENCY = Number(process.argv[3] ?? 20);
const WARM_UP_SECONDS = 5;
const WALLETS = 20;

if (!['localhost', '127.0.0.1'].includes(new URL(BASE).hostname)) {
  throw new Error('This script creates accounts and moves money. Run it against localhost only.');
}

async function call(path, { token, body, key } = {}) {
  const response = await fetch(`${BASE}/api/v1${path}`, {
    method: body ? 'POST' : 'GET',
    headers: {
      ...(body ? { 'Content-Type': 'application/json' } : {}),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(key ? { 'Idempotency-Key': key } : {}),
    },
    body: body ? JSON.stringify(body) : undefined,
  });
  const data = await response.json();
  if (!response.ok) throw new Error(`${path} returned ${response.status} ${data.code}`);
  return data;
}

const admin = (await call('/auth/login', {
  body: { email: 'admin@payledger.test', password: process.env.DEMO_STAFF_PASSWORD ?? 'Staff@12345' },
})).accessToken;

const accounts = await Promise.all(Array.from({ length: WALLETS }, async (_, index) => {
  const email = `load-${crypto.randomUUID()}@payledger.test`;
  const token = (await call('/auth/register', {
    body: { fullName: `Load Test ${index}`, email, password: crypto.randomUUID() },
  })).accessToken;
  const { walletNumber } = await call('/wallets/me', { token });
  await call('/admin/deposits', {
    token: admin, key: crypto.randomUUID(), body: { toWallet: walletNumber, amount: 100000 },
  });
  return { token, walletNumber };
}));

const latencies = [];
let failures = 0;
const measureFrom = performance.now() + WARM_UP_SECONDS * 1000;
const stopAt = measureFrom + SECONDS * 1000;

async function worker() {
  while (performance.now() < stopAt) {
    const from = Math.floor(Math.random() * WALLETS);
    const to = (from + 1 + Math.floor(Math.random() * (WALLETS - 1))) % WALLETS;
    const start = performance.now();
    try {
      await call('/transfers', {
        token: accounts[from].token, key: crypto.randomUUID(),
        body: { toWallet: accounts[to].walletNumber, amount: 1 },
      });
      if (start >= measureFrom) latencies.push(performance.now() - start);
    } catch (error) {
      failures += 1;
      if (failures === 1) console.error('First failure:', error.message);
    }
  }
}
await Promise.all(Array.from({ length: CONCURRENCY }, worker));

latencies.sort((a, b) => a - b);
const percentile = (p) => latencies[Math.min(latencies.length - 1, Math.floor((latencies.length * p) / 100))].toFixed(1);
const integrity = await call('/admin/ledger/integrity', { token: admin });

console.log(`Transfers    ${latencies.length} in ${SECONDS} s with ${CONCURRENCY} concurrent clients`);
console.log(`Throughput   ${(latencies.length / SECONDS).toFixed(0)} transfers/s`);
console.log(`Latency      p50 ${percentile(50)} ms, p95 ${percentile(95)} ms, p99 ${percentile(99)} ms`);
console.log(`Failures     ${failures}`);
console.log(`Books        ${integrity.balanced ? 'balanced' : 'NOT BALANCED'} (${integrity.entries} ledger entries)`);
if (!integrity.balanced || failures > 0) process.exitCode = 1;
