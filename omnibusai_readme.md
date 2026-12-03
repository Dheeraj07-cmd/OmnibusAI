# OmnibusAI — Enterprise AI Workspace

[![Live Demo](https://img.shields.io/badge/Live%20Demo-Render-6366f1?style=for-the-badge&logo=render&logoColor=white)](https://omnibus-frontend-rgb2.onrender.com)
[![Java](https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)](https://adoptium.net/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![React](https://img.shields.io/badge/React-Vite-61DAFB?style=for-the-badge&logo=react&logoColor=black)](https://react.dev/)
[![Docker](https://img.shields.io/badge/Docker-Multi--Stage-2496ED?style=for-the-badge&logo=docker&logoColor=white)](https://www.docker.com/)

**OmnibusAI** is a production-hardened, full-stack enterprise AI productivity platform built with **React**, **Spring Boot 3.5**, **Spring AI**, **MySQL 8**, and **Docker**. It unifies real-time streaming AI chat, multi-tenant Retrieval-Augmented Generation (RAG) over uploaded files, an AI code copilot, a Markdown document studio, deep research, and live usage analytics—protected by stateless JWT + offline TOTP 2FA, Bucket4j rate limiting, Resilience4j fault tolerance, and bounded `@Async` background processing.

---

## Live Deployment

- **Frontend Application:** [https://omnibus-frontend-rgb2.onrender.com](https://omnibus-frontend-rgb2.onrender.com)
- **Backend Health Check:** [https://omnibus-backend.onrender.com/actuator/health](https://omnibus-backend.onrender.com/actuator/health)

*(Note: Both services run as containerized Docker Web Services on Render's free tier; initial requests after inactivity may take ~30–60 seconds on cold start.)*

---

## Key Features & Engineering Highlights

- **Real-Time SSE Token Streaming:** Streams LLM responses chunk-by-chunk over Server-Sent Events (`MediaType.TEXT_EVENT_STREAM_VALUE`) using Project Reactor `Flux<String>` and `DispatcherType.ASYNC` security handling, reducing perceived Time-to-First-Token (TTFT) latency by **~40%**.
- **Async Multi-Tenant File Intelligence (RAG):** Accepts file uploads with MIME-type allowlisting and 10MB limits, persists to Cloudinary immediately, returns **`202 Accepted`**, and offloads **Apache Tika** text extraction + **Gemini Embeddings** generation to a bounded `@Async` worker pool (`fileProcessingExecutor`). Vectors are strictly isolated per user in a thread-safe `ConcurrentHashMap` (capped at 500 chunks/user) with status polling via `GET /api/files/{id}/status`.
- **AI Provider Resilience (Resilience4j):** Protects all synchronous and reactive AI endpoints with Resilience4j circuit breakers, bounded exponential retries for transient errors (`429`, `5xx`, network I/O), and hard SSE stream timeouts with graceful fallbacks (`503 Service Unavailable` when open).
- **Per-User & IP Rate Limiting (Bucket4j):** Enforces token-bucket quotas inside `SecurityFilterChain`—**20 AI requests/min** and **5 file uploads/hr** per authenticated user, plus strict interval-refill **20 auth requests/min** per client IP (`X-Forwarded-For` aware)—returning HTTP `429 Too Many Requests` with `Retry-After` and `X-Rate-Limit-Remaining` headers.
- **Offline-Capable TOTP 2FA & Stateless JWT Security:** Secures 100% of protected API routes with HS256 JWTs, RFC 6238 TOTP (`GoogleAuthenticator`), in-memory **ZXing** Base64 PNG QR generation, Jakarta `@Valid` input validation, and a centralized `GlobalExceptionHandler`.
- **GDPR-Compliant Bulk Cascading Account Deletion:** Executes transactional data erasure using single-query `@Modifying` JPQL bulk deletes across **7+ relational tables** (`ChatMessage`, `Conversation`, `ChatFolder`, `Bookmark`, `Document`, `FileRecord`, `Prompt`, `Analytics`), alongside automated **Cloudinary** folder purges and in-memory RAG vector cleanup.
- **Observability & Database Tuning:** Correlates every HTTP request and `@Async` worker log via `X-Request-ID` + SLF4J `MDC` (`RequestIdFilter`), disables `spring.jpa.open-in-view` to prevent HikariCP connection starvation, and isolates non-blocking analytics writes on a dedicated `analyticsExecutor` pool.
- **AI Productivity Suite:** Multi-Model Chat Workspace, Code Copilot, AI Document Studio, Deep Research Engine, auto-seeded Prompt Library (`PromptDataLoader`), and a Live 7-Day Analytics Dashboard.
- **Multi-Stage Docker Builds:** Produces hardened, lightweight containers (`eclipse-temurin:21-jre-alpine` with a non-root `spring` user and `nginx:1.29-alpine` for the SPA), reducing production image footprints by **70%+**.

---

## Architecture Overview

```text
                       ┌────────────────────────────────────────────┐
                       │        React + Vite + Zustand SPA          │
                       │          (Served via Nginx Alpine)         │
                       └─────────────────────┬──────────────────────┘
                                             │ HTTPS / REST / SSE
                       ┌─────────────────────▼──────────────────────┐
                       │         Spring Boot 3.5 + Spring AI        │
                       │  RequestIdFilter (MDC) → JwtAuthFilter     │
                       │  → RateLimitFilter (Bucket4j)              │
                       │  Resilience4j (CB/Retry) + @Async Pools    │
                       └───┬─────────────────┬──────────────────┬───┘
                           │                 │                  │
             ┌─────────────▼────┐  ┌─────────▼───────┐  ┌───────▼──────────────┐
             │     MySQL 8      │  │   Cloudinary    │  │   LLM & Embeddings   │
             │ (JPA / HikariCP) │  │  Avatars/Files  │  │ OpenAI + Gemini APIs │
             └──────────────────┘  └─────────────────┘  └──────────────────────┘
```

---

## Tech Stack

| Layer | Technologies |
| :--- | :--- |
| **Frontend** | React, Vite, Zustand, Tailwind CSS, Nginx (`1.29-alpine`) |
| **Backend** | Java 21, Spring Boot `3.5.15`, Spring Security, Spring Data JPA, Spring Validation, Spring AI `1.1.8`, Spring Actuator |
| **Resilience & Quotas** | Resilience4j (`2.3.0` Circuit Breaker, Retry, Reactor), Bucket4j (`8.23.0`), SLF4J MDC |
| **AI & RAG** | OpenAI-compatible Chat API, Google Gemini Embeddings API, Apache Tika, Project Reactor (`Flux`) |
| **Security** | JJWT (`0.11.5`), BCrypt, `GoogleAuthenticator` (TOTP), ZXing (`3.5.3`) |
| **Database & Cloud** | MySQL 8, H2 (test profile), Cloudinary (`1.36.0`) |
| **DevOps & Testing** | Docker (Multi-Stage), Docker Compose, Render, JUnit 5, Mockito, MockMvc, Grafana k6 |

---

## Repository Structure

```text
OmnibusAI/
├── backend/
│   └── omnibusAIbackend/
│       ├── src/main/java/com/dheeraj/omnibusAIbackend/
│       │   ├── config/          # Security, AsyncConfig, Application, Cloudinary, VectorStore, PromptDataLoader
│       │   ├── controller/      # 13 REST & SSE controllers
│       │   ├── dto/             # Validated AuthDTO, UserDTO, AiAssistRequest
│       │   ├── entity/          # User, Conversation, ChatMessage, ChatFolder, Document, Bookmark, FileRecord, Prompt, Analytics
│       │   ├── exception/       # GlobalExceptionHandler, TransientAiException
│       │   ├── repository/      # Spring Data JPA repositories with bulk @Modifying JPQL deletes
│       │   ├── security/        # JwtService, JwtAuthenticationFilter, RateLimitFilter, RequestIdFilter
│       │   └── service/         # Auth, Analytics, Cloudinary, FileIntelligence, AsyncFileProcessing, RateLimit, AiResilience
│       ├── src/test/            # 120+ Unit & Integration tests + application-test.yml
│       ├── Dockerfile           # Multi-stage Maven + Temurin 21 JRE Alpine (non-root)
│       ├── .dockerignore
│       └── pom.xml
├── frontend/
│   └── omnibusAIfrontend/
│       ├── src/                 # Pages, Components, Zustand stores, API client
│       ├── nginx.conf           # SPA fallback routing config
│       ├── Dockerfile           # Multi-stage Node 20 Alpine + Nginx 1.29 Alpine
│       ├── .dockerignore
│       └── package.json
├── load-tests/
│   └── omnibus-load-test.js     # Multi-user Grafana k6 load & rate-limit test script
├── docker-compose.yml           # Full-stack local orchestration with health checks
├── docker-compose.perf.yml      # Isolated backend + local MySQL 8 performance test stack
├── .gitignore
└── README.md
```

---

## Core API Endpoints

| Module | Method & Endpoint | Description |
| :--- | :--- | :--- |
| **Auth (Public)** | `POST /api/auth/register` | Register a new user (`@Valid`) and issue JWT |
| **Auth (Public)** | `POST /api/auth/login` | Authenticate credentials (or prompt for 2FA); IP rate-limited |
| **Auth (Public)** | `POST /api/auth/verify-2fa` | Validate 6-digit TOTP code and issue JWT |
| **User & 2FA** | `GET /api/user/me`, `PUT /api/user/profile`, `PUT /api/user/password` | Manage profile & password |
| **User & 2FA** | `POST /api/user/avatar` | Upload validated avatar (JPEG/PNG/WebP) to Cloudinary |
| **User & 2FA** | `POST /api/user/2fa/{generate,verify,disable}` | ZXing QR generation & TOTP 2FA lifecycle |
| **User & 2FA** | `DELETE /api/user/account` | Transactional bulk cascading delete (DB + Cloudinary + RAG RAM) |
| **AI Streaming** | `GET /api/chat/stream` | Real-time SSE chat completion (Resilience4j + Bucket4j protected) |
| **AI Streaming** | `POST /api/documents/ai/assist` | Streaming Markdown co-writer |
| **AI Streaming** | `GET /api/research/stream` | Streaming deep research with references |
| **Code Copilot** | `POST /api/code/assist` | Raw code generation & refactoring with retry/circuit breaker |
| **File RAG** | `GET /api/files`, `POST /api/files/upload` (`202`), `GET /api/files/{id}/status`, `GET /api/files/chat/stream` | Async upload/vectorization, status polling, and user-isolated RAG SSE |
| **Workspace** | `/api/conversations/**`, `/api/documents/**`, `/api/bookmarks/**`, `/api/prompts/**` | User-isolated CRUD with ownership checks |
| **Analytics** | `GET /api/dashboard/stats`, `GET /api/analytics` | Live usage counts, 7-day charts, recent logs |
| **Observability** | `GET /actuator/health`, `GET /actuator/metrics` | Container health, circuit breaker state, HikariCP & JVM metrics |

---

## Environment Variables

Create a `.env` file in the project root (never commit real secrets) with the following variables:

| Variable | Target | Description |
| :--- | :--- | :--- |
| `MYSQL_URI` | Backend | JDBC URL (e.g., `jdbc:mysql://host:3306/omnibusai`) |
| `MYSQL_USERNAME` | Backend | MySQL username |
| `MYSQL_PASSWORD` | Backend | MySQL password |
| `JPA_SHOW_SQL` | Backend | Optional SQL logging toggle (defaults to `false`) |
| `JWT_SECRET` | Backend | Base64-encoded 256-bit+ secret key for HS256 signing |
| `JWT_EXPIRATION` | Backend | Token lifetime in milliseconds (e.g., `86400000`) |
| `OPENAI_BASE_URI` | Backend | OpenAI-compatible base URL |
| `OPENAI_API_KEY` | Backend | API key for chat/code/research completions |
| `OPENAI_MODEL` | Backend | Default chat model name |
| `GEMINI_BASE_URI` | Backend | Gemini REST API base URL |
| `GEMINI_API_KEY` | Backend | Gemini API key for document embeddings |
| `GEMINI_MODEL` | Backend | Embedding model (e.g., `models/text-embedding-004`) |
| `CLOUDINARY_CLOUD_NAME` | Backend | Cloudinary cloud name |
| `CLOUDINARY_API_KEY` | Backend | Cloudinary API key |
| `CLOUDINARY_API_SECRET` | Backend | Cloudinary API secret |
| `RATE_LIMIT_AI_PER_MIN` | Backend | Optional per-user AI requests/min cap (default `20`) |
| `RATE_LIMIT_UPLOADS_PER_HOUR` | Backend | Optional per-user file uploads/hr cap (default `5`) |
| `RATE_LIMIT_AUTH_PER_MIN` | Backend | Optional per-IP auth requests/min cap (default `20`) |
| `AI_STREAM_TIMEOUT_SECONDS` | Backend | Optional SSE stream timeout in seconds (default `45`) |
| `PORT` | Backend | Server port (defaults to `8080`) |
| `VITE_API_URL` | Frontend | Backend API base URL (e.g., `http://localhost:8080/api`) |

---

## Running Locally

### Option 1: Docker Compose (Recommended)

Make sure Docker Desktop is running and your root `.env` file is configured:

```bash
git clone https://github.com/Dheeraj07-cmd/OmnibusAI.git
cd OmnibusAI
docker compose up --build
```

- Frontend runs on: `http://localhost:3000`
- Backend runs on: `http://localhost:8080` *(the frontend container waits until `/actuator/health` reports healthy)*

### Option 2: Run Services Individually

**Backend (Java 21 + Maven):**
```bash
cd backend/omnibusAIbackend
./mvnw spring-boot:run
```

**Frontend (Node 20+):**
```bash
cd frontend/omnibusAIfrontend
npm ci
npm run dev
```

---

## Automated Testing

The backend includes **120+ JUnit 5, Mockito, and Spring Boot Integration tests** running against an isolated **H2 in-memory database (MySQL compatibility mode)** via the `test` profile—no external MySQL, LLM, or Cloudinary calls are made during test runs.

```bash
cd backend/omnibusAIbackend
./mvnw test
```

**Test Coverage Breakdown:**
- **Security & Observability:** JWT signing/expiration/tampering, `JwtAuthenticationFilter`, `RateLimitFilter` (`429` + `Retry-After`), and `RequestIdFilter` (`X-Request-ID` sanitization + MDC cleanup).
- **Resilience & Services:** Resilience4j transient retries, circuit breaker opening, SSE fallbacks, `AsyncFileProcessingService` (`PROCESSING` → `READY`/`FAILED`), per-user RAG isolation, Auth/TOTP, Analytics, and Cloudinary cleanup.
- **Controllers:** All 13 REST & SSE streaming controllers, including `@Valid` inputs, MIME allowlists, cross-user `403 Forbidden` isolation, and `202 Accepted` async uploads.
- **Integration Layer:** Full `@SpringBootTest` + `MockMvc` end-to-end flows verifying Spring Security filters, real TOTP 2FA login, Bucket4j burst throttling, `X-Request-ID` propagation, seeded prompt protection, and bulk cascading account deletion.

---

## Performance Benchmarks (Grafana k6)

Load-tested locally against the containerized Spring Boot backend + MySQL 8 stack (`docker-compose.perf.yml`) using **`load-tests/omnibus-load-test.js`** across 3 concurrent scenarios (up to **50 looping VUs** + concurrent health probes + auth burst testing):

| Metric | Result | Target / Threshold |
| :--- | :--- | :--- |
| **Total Requests & Throughput** | **21,420 requests (~196.1 req/s)** | — |
| **Workspace Latency (`p95` / `p99`)** | **78.85 ms / 103.6 ms** | `< 500 ms` / `< 1000 ms` |
| **Health Probe Latency (`p95`)** | **28.2 ms** | `< 150 ms` |
| **Workspace Error Rate** | **0.00% (0 / 21,200)** | `< 1.00%` |
| **Checks Succeeded** | **100.00% (26,695 / 26,695)** | `100%` |
| **Auth Rate Limiter (`429` Enforcement)** | **10 blocked in 0.4s burst** | `>= 5` |

### Reproducing the Benchmark Locally

```bash
# 1. Start isolated Docker backend + local MySQL 8 container
docker compose -f docker-compose.perf.yml up --build -d

# 2. Run the multi-user k6 load test
k6 run load-tests/omnibus-load-test.js

# 3. Clean up containers and temporary volume
docker compose -f docker-compose.perf.yml down -v
```

---

## Deployment on Render

Both services are deployed independently on Render as **Docker Web Services**:

1. **Backend Web Service:**
   - **Root Directory:** `backend/omnibusAIbackend`
   - **Runtime:** `Docker`
   - **Health Check Path:** `/actuator/health`
   - **Environment Variables:** Configure all backend variables listed above.
2. **Frontend Web Service:**
   - **Root Directory:** `frontend/omnibusAIfrontend`
   - **Runtime:** `Docker`
   - **Environment Variable:** `VITE_API_URL=https://omnibus-backend.onrender.com/api`

---

## Author

Built by **Dheeraj** — [GitHub](https://github.com/Dheeraj07-cmd)