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
|   Backend: Spring Boot 3.4 + Java 17 (Docker)     |   Hosted on Render
|   - Spring Security 6 (HS256 JWT + Supabase JWKS) |
|   - Spring Data JPA + Flyway + Pessimistic Lock   |
|   - Directional Order State Machine & Webhooks    |
|   - Springdoc OpenAPI (Swagger UI)                |
+-------------------------+-------------------------+
                          | JDBC (HikariCP -> Supavisor Pooler)
                          v
+---------------------------------------------------+
|   Database: Shared Supabase PostgreSQL            |
|   - Storefront tables (products, orders, items)   |
|   - Flyway-managed (admin_customer_view, logs)    |
+---------------------------------------------------+
```

## Monorepo Layout

- `backend/` — Spring Boot 3 REST API, Flyway migrations, JUnit 5 + MockMvc tests, multi-stage `Dockerfile`
- `frontend/` — Vue 3 + Vite admin dashboard, Vitest unit tests, `vercel.json` SPA routing
- `docker-compose.yml` — Local PostgreSQL 16 seeded with Storefront schema
- `render.yaml` — Render Docker Web Service Blueprint
- `.github/workflows/ci.yml` — GitHub Actions CI (Backend tests + JAR + Docker build, Frontend tests + `vue-tsc` + Vite build)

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

1. **Backend (Render)**: Connect this repo via `New -> Blueprint` (uses `render.yaml`) or `New -> Web Service` (Docker, Root Directory `backend`, Health Check `/actuator/health`). Configure `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `CORS_ALLOWED_ORIGINS`, `DEMO_ADMIN_PASSWORD`, and `SUPABASE_URL`.
2. **Frontend (Vercel)**: Import this repo, set Root Directory to `frontend`, and set `VITE_API_BASE_URL` to your Render backend URL (e.g. `https://spring-orderflow-api.onrender.com`).
3. Update `CORS_ALLOWED_ORIGINS` on Render to include your Vercel domain (e.g. `https://spring-orderflow.vercel.app`).
