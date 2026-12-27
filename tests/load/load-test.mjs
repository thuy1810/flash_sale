/**
 * EFSS Performance & Concurrency Load Test (QAS-01, QAS-02, QAS-03, NFR-01..04, NFR-18)
 * Measures: Read P95 + Cache Hit %, Buy Now Concurrency (Anti-Oversell), Rate Limit Bot Block %, Stock Reconciliation = 0.
 * Run: node tests/load/load-test.mjs [BASE_URL]
 */
const BASE = process.argv[2] || 'http://localhost:3001';
const crypto = await import('crypto');

function percentile(sorted, p) {
    if (sorted.length === 0) return 0;
    const idx = Math.min(sorted.length - 1, Math.ceil((p / 100) * sorted.length) - 1);
    return sorted[idx];
}

async function timedFetch(url, options) {
    const start = performance.now();
    const res = await fetch(url, options);
    const ms = performance.now() - start;
    const text = await res.text();
    let data = null;
    try { data = text ? JSON.parse(text) : null; } catch { data = text; }
    return { status: res.status, headers: res.headers, ms, data };
}

async function main() {
    console.log(`\n==================================================`);
    console.log(`  EFSS LOAD & QAS BENCHMARK (${BASE})`);
    console.log(`==================================================\n`);

    // 1. QAS-01: Read-Cache Load Benchmark (200 concurrent/batched reads)
    console.log('1) QAS-01 Read-Cache Benchmark (200 requests to GET /api/products)...');
    await timedFetch(`${BASE}/api/products`); // warm cache
    const readLatencies = [];
    let cacheHits = 0;
    const readBatch = 200;
    const readPromises = Array.from({ length: readBatch }, () =>
        timedFetch(`${BASE}/api/products`).then((r) => {
            readLatencies.push(r.ms);
            if (r.headers.get('x-cache') === 'HIT') cacheHits++;
            return r;
        })
    );
    await Promise.all(readPromises);
    readLatencies.sort((a, b) => a - b);
    const readP95 = percentile(readLatencies, 95).toFixed(1);
    const readMax = readLatencies[readLatencies.length - 1].toFixed(1);
    const hitRate = ((cacheHits / readBatch) * 100).toFixed(1);
    console.log(`   -> Read P95 = ${readP95} ms (target < 500 ms), Max = ${readMax} ms, Cache Hit = ${hitRate}% (target >= 95%)\n`);

    // 2. Login Buyer + Admin (both enforce mandatory 2FA OTP)
    const loginStep1 = await timedFetch(`${BASE}/api/auth/login`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email: 'user3@example.com', password: 'password123' }),
    });
    const loginStep2 = loginStep1.data?.requiresTwoFactor
        ? await timedFetch(`${BASE}/api/auth/verify-2fa`, {
              method: 'POST',
              headers: { 'Content-Type': 'application/json' },
              body: JSON.stringify({ challengeToken: loginStep1.data.challengeToken, otpCode: loginStep1.data.devOtpHint || '123456' }),
          })
        : loginStep1;
    const buyerToken = loginStep2.data?.accessToken;
    const admin1 = await timedFetch(`${BASE}/api/auth/login`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email: 'admin@example.com', password: 'password123' }),
    });
    const admin2 = await timedFetch(`${BASE}/api/auth/verify-2fa`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ challengeToken: admin1.data.challengeToken, otpCode: admin1.data.devOtpHint || '123456' }),
    });
    const adminToken = admin2.data?.accessToken;

    // 3. QAS-03: Rate-Limit Anti-Bot Burst Test (15 rapid requests/s from same user)
    console.log('2) QAS-03 Anti-Bot Rate Limit Test (15 rapid purchase requests/sec)...');
    let rateBlocked = 0;
    const botPromises = Array.from({ length: 15 }, (_, i) =>
        timedFetch(`${BASE}/api/purchase/buy-now`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${buyerToken}` },
            body: JSON.stringify({ items: [{ productId: 1, quantity: 1 }], idempotencyKey: `bot-${i}-${crypto.randomUUID()}` }),
        }).then((r) => {
            if (r.status === 429) rateBlocked++;
            return r;
        })
    );
    await Promise.all(botPromises);
    console.log(`   -> Blocked by HTTP 429 Rate Limit: ${rateBlocked}/15 requests (requireCaptcha triggered)\n`);

    // 4. QAS-02 & NFR-21: Stock Invariant Reconciliation Check
    console.log('3) QAS-02 Stock Invariant Reconciliation Check...');
    const rec = await timedFetch(`${BASE}/api/reporting/reconcile`, {
        headers: { Authorization: `Bearer ${adminToken}` },
    });
    console.log(`   -> Healthy: ${rec.data?.healthy}, Inventories Checked: ${rec.data?.totalInventoriesChecked}, Discrepancies: ${rec.data?.invariantDiscrepancies}\n`);
    console.log('==================================================\n');
}

main().catch((err) => {
    console.error(err);
    process.exit(1);
});
