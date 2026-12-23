# OrderFlow — Spring Boot 3 + Vue 3 Admin System

[![OrderFlow CI](https://github.com/newesp/spring-orderflow/actions/workflows/ci.yml/badge.svg)](https://github.com/newesp/spring-orderflow/actions/workflows/ci.yml)
[![Java 17](https://img.shields.io/badge/Java-17%20LTS-ED8B00?logo=openjdk)](https://adoptium.net/)
[![Spring Boot 3.4](https://img.shields.io/badge/Spring%20Boot-3.4-6DB33F?logo=springboot)](https://spring.io/projects/spring-boot)
[![Vue 3](https://img.shields.io/badge/Vue-3%20%2B%20TypeScript-4FC08D?logo=vuedotjs)](https://vuejs.org/)

Retail Order & Catalog Management Admin System built with **Spring Boot 3 (Java 17)** and **Vue 3 (TypeScript)**, sharing the **Supabase PostgreSQL** schema with [Modern Storefront](https://github.com/newesp/modern-storefront) and serving as the Java counterpart to [laravel-orderflow](https://github.com/newesp/laravel-orderflow).

## Architecture

```text
+---------------------------------------------------+
|   Frontend: Vue 3 + TypeScript + Pinia + Tailwind |   Hosted on Vercel
|   (Axios JWT Interceptor + Vue Router Guards)     |
+-------------------------+-------------------------+
                          | HTTPS REST API (Bearer JWT)
                          v
+---------------------------------------------------+
|   Backend: Spring Boot 3.4 + Java 17 (Docker)     |   Hosted on Render (Singapore)
|   - Spring Security 6 (HS256 JWT + Supabase JWKS) |
|   - Spring Data JPA + Flyway + Pessimistic Lock   |
|   - Redis Cache-Aside + JWT Blacklist + Lua Limit |
|   - Directional Order State Machine & Webhooks    |
|   - Springdoc OpenAPI (Swagger UI)                |
+------------+-------------------------+------------+
             | JDBC (HikariCP -> Supavisor)   | Redis TLS (Lettuce, Fail-Open)
             v                                v
+----------------------------+  +------------------------------------+
| Shared Supabase PostgreSQL |  | Upstash Redis (Singapore, TLS)     |
| - Storefront tables        |  | - Dashboard 60s Cache + sync lock  |
| - Flyway views & logs      |  | - JWT jti Logout Blacklist (TTL)   |
+----------------------------+  | - Atomic Lua Sliding-Window Limit  |
                                +------------------------------------+
```

## Performance Benchmarks (10,000 Orders on Render Free + Supabase + Upstash)

Measured live against `GET /api/admin/dashboard` (`total_orders=10,000`, `total_revenue=NT$ 41,899,710`, `DB_POOL_SIZE=5`) using [scripts/bench-dashboard.mjs](scripts/bench-dashboard.mjs) (5 timed rounds per stage after warmup, 0 payload mismatches). SQL query counts are verified in [DashboardQueryCountBaselineTest.java](backend/src/test/java/com/orderflow/integration/DashboardQueryCountBaselineTest.java) and [RedisPostgresTestcontainersIntegrationTest.java](backend/src/test/java/com/orderflow/integration/RedisPostgresTestcontainersIntegrationTest.java).

| Stage & Concurrency | SQL / Request | Errors | p50 Median (5-Round Range) | p95 Median (5-Round Range) | Throughput (Range) | Primary Limiter |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| Baseline (`c=3`) | 12 (in-memory paging) | 36 / 45 (OOM) | Round 1: 6,692.13 ms | Round 1: 9,210.69 ms | Round 1: 0.4 req/s | `HHH90003004` loading 10k orders + 20k items into 512MB RAM + 12 DB RTTs |
| Stage 1: SQL Fix (`c=3`, Cache Miss) | 6 | 0 / 45 | 1,097.42 ms (998.73–1,205.72 ms) | 1,497.40 ms (1,208.12–1,798.07 ms) | 2.7 req/s (2.2–2.8) | 6 sequential Render-to-Supabase network RTTs |
| Stage 2: Redis Hit (`c=3`) | 0 | 0 / 45 | **298.93 ms** (298.68–399.30 ms) | **478.72 ms** (410.30–618.44 ms) | **7.0 req/s** (6.8–8.9) | Client-to-Render HTTPS RTT (~210–260 ms) + Upstash TLS |
| Stage 1: SQL Fix (`c=5`, Cache Miss) | 6 | 0 / 75 | 1,091.88 ms (899.90–1,271.31 ms) | 1,492.21 ms (1,170.85–1,800.31 ms) | 4.2 req/s (3.2–5.0) | 6 sequential Render-to-Supabase network RTTs |
| Stage 2: Redis Hit (`c=5`) | 0 | 0 / 75 | **397.85 ms** (396.76–494.76 ms) | **600.39 ms** (499.54–605.67 ms) | **11.5 req/s** (9.4–11.6) | Render Free 0.1 CPU + HTTPS & Upstash TLS RTT |

Key optimizations applied:
- **SQL Aggregation & Pagination**: Consolidated 7 `orders` queries and 2 `products` queries into single JPQL aggregations, and replaced `@EntityGraph` + `Pageable` (`HHH90003004`) with two-step ID pagination (`LIMIT 6` in DB).
- **Redis Cache-Aside + Fail-Open**: Cached `DashboardMetricsResponse` (60s TTL, `sync = true` anti-stampede, Jackson serializer for Java records) with `TransactionSynchronizationManager.afterCommit()` eviction on order/product writes and automatic fallback to PostgreSQL on Redis failure.
- **Distributed Auth & Rate Limiting**: Added JWT `jti` revocation in Redis on `/api/admin/logout` and an atomic Lua sliding-window rate limiter (`ZSET`) protecting `/api/admin/login`.

## Monorepo Layout

- `backend/` — Spring Boot 3 REST API, Flyway migrations, JUnit 5 + MockMvc + Testcontainers (PostgreSQL 16 & Redis 7) tests, multi-stage `Dockerfile`
- `frontend/` — Vue 3 + Vite admin dashboard, Vitest unit tests, `vercel.json` SPA routing
- `scripts/` — 10k-order Chinese dataset seeder (`seed-supabase-10k-orders.sql`) and zero-dependency Node.js benchmark (`bench-dashboard.mjs`)
- `docker-compose.yml` — Local PostgreSQL 16 (seeded with Storefront schema) and Redis 7
- `render.yaml` — Render Docker Web Service Blueprint
- `.github/workflows/ci.yml` — GitHub Actions CI (Backend 27 tests including Testcontainers + JAR + Docker build, Frontend tests + `vue-tsc` + Vite build)
- `.github/workflows/keep-alive.yml` — Scheduled 3-day health ping to prevent Supabase and free Redis inactivity pauses

## Local Quick Start

### 1. Run Automated Tests (No Docker Required)

```powershell
# Backend (15 tests: unit + SpringBootTest MockMvc)
cd backend
.\mvnw.cmd test

# Frontend (Vitest + TypeScript + Vite build)
cd ..\frontend
npm ci
npm run test
npm run build
```

### 2. Run Full Stack Locally (Docker PostgreSQL 16)

```powershell
# Start local PostgreSQL 16 with seeded data
docker compose up -d

# Terminal 1: Start Spring Boot (http://localhost:8080)
cd backend
.\mvnw.cmd spring-boot:run

# Terminal 2: Start Vue 3 dev server (http://localhost:5173)
cd frontend
npm run dev
```

- Admin UI: http://localhost:5173 (Demo Admin: `demo@example.com` / `demo1234`)
- Swagger UI: http://localhost:8080/swagger-ui.html
- Health Check: http://localhost:8080/actuator/health

## Deployment (Render + Vercel)

1. **Backend (Render)**: Connect this repo via `New -> Blueprint` (uses `render.yaml`) or `New -> Web Service` (Docker, Root Directory `backend`, Health Check `/actuator/health`). Configure `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `CORS_ALLOWED_ORIGINS`, `DEMO_ADMIN_PASSWORD`, `SUPABASE_URL`, `REDIS_ENABLED=true`, and `REDIS_URL` (`rediss://...` from Upstash Singapore).
2. **Frontend (Vercel)**: Import this repo, set Root Directory to `frontend`, and set `VITE_API_BASE_URL` to your Render backend URL (e.g. `https://spring-orderflow-api.onrender.com`).
3. Update `CORS_ALLOWED_ORIGINS` on Render to include your Vercel domain (e.g. `https://spring-orderflow.vercel.app`).
