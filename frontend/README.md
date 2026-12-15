# OrderFlow Admin Frontend (Vue 3 + TypeScript + Vite)

Admin console built with **Vue 3 (`<script setup>`)**, **TypeScript**, **Pinia**, **Vue Router 4**, **Axios**, and **Tailwind CSS v4**, consuming the Spring Boot 3 REST API (`../backend`).

## Commands

```powershell
npm install
npm run dev      # http://localhost:5173 (proxies /api -> http://localhost:8080)
npm run test     # Vitest unit tests
npm run build    # TypeScript type-check (vue-tsc) + production Vite build
```

## Vercel Deployment

- Set Root Directory to `frontend`
- Set Environment Variable `VITE_API_BASE_URL` to your deployed Spring Boot backend URL (e.g. `https://orderflow-api.onrender.com`)
- `vercel.json` is preconfigured with SPA fallback rewrites.
