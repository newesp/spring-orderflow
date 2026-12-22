#!/usr/bin/env node
/**
 * OrderFlow Dashboard API Benchmark Script (Zero external dependencies, Node 18+)
 *
 * Usage:
 *   node scripts/bench-dashboard.mjs
 *   BASE_URL=http://localhost:8080 ROUNDS=5 REQUESTS=200 CONCURRENCY=10 node scripts/bench-dashboard.mjs
 *
 * Env vars:
 *   BASE_URL     Backend base URL (default: http://localhost:8080)
 *   EMAIL        Demo admin email (default: demo@example.com)
 *   PASSWORD     Demo admin password (default: demo1234)
 *   WARMUP       Warmup request count before timing (default: 50)
 *   ROUNDS       Number of timed rounds (default: 5)
 *   REQUESTS     Requests per round (default: 200)
 *   CONCURRENCY  Concurrent in-flight requests (default: 10)
 *   LABEL        Optional label for the report (default: baseline)
 */

import { performance } from "node:perf_hooks";

const BASE_URL = (process.env.BASE_URL || "http://localhost:8080").replace(/\/$/, "");
const EMAIL = process.env.EMAIL || "demo@example.com";
const PASSWORD = process.env.PASSWORD || "demo1234";
const WARMUP = Number(process.env.WARMUP || 50);
const ROUNDS = Number(process.env.ROUNDS || 5);
const REQUESTS = Number(process.env.REQUESTS || 200);
const CONCURRENCY = Number(process.env.CONCURRENCY || 10);
const LABEL = process.env.LABEL || "baseline";

function percentile(sorted, p) {
  if (sorted.length === 0) return 0;
  const idx = Math.min(sorted.length - 1, Math.ceil((p / 100) * sorted.length) - 1);
  return sorted[Math.max(0, idx)];
}

function median(values) {
  const sorted = [...values].sort((a, b) => a - b);
  const mid = Math.floor(sorted.length / 2);
  return sorted.length % 2 === 0 ? (sorted[mid - 1] + sorted[mid]) / 2 : sorted[mid];
}

function fmt(ms) {
  return `${ms.toFixed(2)} ms`;
}

async function login() {
  const res = await fetch(`${BASE_URL}/api/admin/login`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ email: EMAIL, password: PASSWORD }),
  });

  if (!res.ok) {
    const text = await res.text();
    throw new Error(`Login failed (${res.status}): ${text}`);
  }

  const json = await res.json();
  const token = json?.data?.access_token || json?.data?.token;
  if (!token) {
    throw new Error(`Login response missing data.access_token: ${JSON.stringify(json)}`);
  }
  return token;
}

async function hitDashboard(token) {
  const start = performance.now();
  try {
    const res = await fetch(`${BASE_URL}/api/admin/dashboard`, {
      method: "GET",
      headers: {
        Authorization: `Bearer ${token}`,
        Accept: "application/json",
      },
    });
    const elapsed = performance.now() - start;

    if (res.status !== 200) {
      await res.text().catch(() => "");
      return { ok: false, status: res.status, elapsed, reason: `HTTP ${res.status}` };
    }

    const body = await res.json();
    const valid =
      body?.success === true &&
      typeof body?.data?.total_orders === "number" &&
      typeof body?.data?.total_revenue === "number";

    if (!valid) {
      return { ok: false, status: res.status, elapsed, reason: "Invalid response payload" };
    }

    return {
      ok: true,
      status: res.status,
      elapsed,
      totalOrders: body.data.total_orders,
      totalRevenue: body.data.total_revenue,
    };
  } catch (err) {
    const elapsed = performance.now() - start;
    return { ok: false, status: 0, elapsed, reason: err.message };
  }
}

async function runBatch(token, totalRequests, concurrency) {
  let issued = 0;
  const latencies = [];
  let errors = 0;
  let sampleOrders = null;
  let sampleRevenue = null;
  const errorReasons = new Map();

  const batchStart = performance.now();

  async function worker() {
    while (true) {
      const current = issued++;
      if (current >= totalRequests) break;

      const result = await hitDashboard(token);
      if (result.ok) {
        latencies.push(result.elapsed);
        if (sampleOrders === null) {
          sampleOrders = result.totalOrders;
          sampleRevenue = result.totalRevenue;
        }
      } else {
        errors++;
        errorReasons.set(result.reason, (errorReasons.get(result.reason) || 0) + 1);
      }
    }
  }

  const workers = Array.from({ length: Math.min(concurrency, totalRequests) }, () => worker());
  await Promise.all(workers);

  const batchSeconds = (performance.now() - batchStart) / 1000;
  const sorted = [...latencies].sort((a, b) => a - b);

  return {
    totalRequests,
    okCount: latencies.length,
    errors,
    errorReasons: Object.fromEntries(errorReasons),
    rps: latencies.length / batchSeconds,
    p50: percentile(sorted, 50),
    p95: percentile(sorted, 95),
    p99: percentile(sorted, 99),
    min: sorted[0] || 0,
    max: sorted[sorted.length - 1] || 0,
    sampleOrders,
    sampleRevenue,
  };
}

async function main() {
  console.log(`=== OrderFlow Dashboard Benchmark [${LABEL}] ===`);
  console.log(`Target:      ${BASE_URL}/api/admin/dashboard`);
  console.log(`Config:      warmup=${WARMUP}, rounds=${ROUNDS}, requests/round=${REQUESTS}, concurrency=${CONCURRENCY}`);

  const token = await login();

  // Warmup
  const warmup = await runBatch(token, WARMUP, CONCURRENCY);
  if (warmup.errors > 0) {
    console.error(`Warmup failed with ${warmup.errors} errors:`, warmup.errorReasons);
    process.exit(1);
  }
  console.log(
    `Warmup OK:   ${warmup.okCount}/${WARMUP} (total_orders=${warmup.sampleOrders}, total_revenue=${warmup.sampleRevenue})`
  );
  console.log("");

  const results = [];
  for (let r = 1; r <= ROUNDS; r++) {
    const res = await runBatch(token, REQUESTS, CONCURRENCY);
    results.push(res);
    const errDetail = res.errors > 0 ? ` reasons=${JSON.stringify(res.errorReasons)}` : "";
    console.log(
      `Round ${r}/${ROUNDS}: ok=${res.okCount}/${res.totalRequests} err=${res.errors} ` +
        `p50=${fmt(res.p50)} p95=${fmt(res.p95)} p99=${fmt(res.p99)} rps=${res.rps.toFixed(1)}${errDetail}`
    );
  }

  const totalErrors = results.reduce((sum, r) => sum + r.errors, 0);
  const p50s = results.map((r) => r.p50);
  const p95s = results.map((r) => r.p95);
  const rpsList = results.map((r) => r.rps);

  console.log("");
  console.log("--- Summary (Median / Min-Max across rounds) ---");
  console.log(`Errors:      ${totalErrors} / ${ROUNDS * REQUESTS}`);
  console.log(`Data check:  total_orders=${results[0]?.sampleOrders}, total_revenue=${results[0]?.sampleRevenue}`);
  console.log(`p50:         ${fmt(median(p50s))}  (range ${fmt(Math.min(...p50s))} .. ${fmt(Math.max(...p50s))})`);
  console.log(`p95:         ${fmt(median(p95s))}  (range ${fmt(Math.min(...p95s))} .. ${fmt(Math.max(...p95s))})`);
  console.log(
    `Throughput:  ${median(rpsList).toFixed(1)} req/s  (range ${Math.min(...rpsList).toFixed(1)} .. ${Math.max(...rpsList).toFixed(1)} req/s)`
  );

  if (totalErrors > 0) {
    process.exit(1);
  }
}

main().catch((err) => {
  console.error("Benchmark error:", err.message);
  process.exit(1);
});
