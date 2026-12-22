# Daily Checker

Automated Gmail-to-tracker dashboard: classify incoming job alerts into custom tables with AI or keyword rules, and review everything in one clean view.

**Live App:** [https://chitu-daily-checker.netlify.app](https://chitu-daily-checker.netlify.app) — click the one-click **"Try Live Demo"** button on the sign-in screen to explore the dashboard without logging in.

[![Java 17](https://img.shields.io/badge/Java-17-orange.svg)](https://openjdk.org/projects/jdk/17/)
[![Spring Boot 3](https://img.shields.io/badge/Spring%20Boot-3-6DB33F.svg)](https://spring.io/projects/spring-boot)
[![React](https://img.shields.io/badge/React-Vite-61DAFB.svg)](https://react.dev/)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-Neon-4169E1.svg)](https://neon.tech/)
[![Render](https://img.shields.io/badge/Deploy-Render-46E3B7.svg)](https://render.com/)
[![Netlify](https://img.shields.io/badge/Deploy-Netlify-00C7B7.svg)](https://www.netlify.com/)

## Tech Stack
- **Backend:** Java 17, Spring Boot 3, Hibernate 6 / Spring Data JPA, Spring Security OAuth2 (Google), Spring Validation
- **Database:** PostgreSQL on Neon
- **Frontend:** React (Vite), Tailwind CSS, Axios
- **AI:** Gemini API (Bring-Your-Own-Key, verified on save, AES-256-GCM encrypted at rest) with deterministic `RULE_BASED` fallback
- **Infra:** Docker + Render (API), Netlify (SPA), GitHub

## Architecture

```mermaid
flowchart LR
    UI["React (Netlify)"] -->|"HTTPS / REST + session cookie"| API["Spring Boot API (Render)"]
    API -->|"OAuth2 + Gmail API (read-only)"| GMAIL["Gmail API"]
    API -->|"BYOK JSON classification"| GEMINI["Gemini API (BYOK)"]
    API -->|"JPA / Hibernate"| DB[("PostgreSQL (Neon)")]
```

## What It Does
1. Sign in with Google (read-only Gmail scope, offline access for scheduled syncs).
2. Optionally add your own Gemini API key; without one, keyword rules classify emails.
3. Define custom tracker tables (name, description, columns, empty message, fallback keywords).
4. Sync the last 7 days of Gmail manually or on a per-user schedule; classify emails, extract the exact columns you defined, and deduplicate by `emailMessageId`.
5. Entries auto-clear at the user's configured local time.

## OOPs & Design Patterns Used
- **Inheritance with `@MappedSuperclass`:** `BaseAuditEntity` centralizes surrogate `id`, `createdAt`, and `updatedAt` lifecycle callbacks (`@PrePersist`, `@PreUpdate`) for all JPA entities.
- **Strategy pattern:** `EmailClassifier` interface with interchangeable `GeminiEmailClassifier` and `RuleBasedEmailClassifier` implementations chosen per user.
- **Factory pattern:** `ClassifierFactory` selects the active strategy based on the user's stored Gemini key configuration.
- **JPA `AttributeConverter`:** `EncryptedStringConverter` transparently encrypts `googleAccessToken`, `googleRefreshToken`, and `geminiApiKey` at rest with AES-256-GCM using `AES_SECRET_KEY`.
- **DTO encapsulation:** `TrackerDto`, `EmailEntryDto`, `SyncResultDto`, `UserDto`, and `ErrorResponse` keep persistence entities out of the HTTP boundary.
- **Global exception handling:** `@RestControllerAdvice` in `ApiExceptionHandler` returns consistent `ErrorResponse` payloads across all controllers.
- **Dependency injection:** constructor-based Spring beans for `GmailService`, `GeminiClientService`, `SyncService`, and `DailySchedulerService`.

## Engineering Highlights
- **Parallel Gmail fetching with bounded concurrency:** `GmailService` uses `Executors.newFixedThreadPool(5)` with `CompletableFuture.supplyAsync(...)` to fetch message details in parallel while collecting results in deterministic order; a single token snapshot is captured before workers start, individual failures are skipped cleanly (status-only logs), and the executor is always shut down in `finally` to avoid thread leaks on small containers.
- **Gemini Free Tier friendly batching:** `GeminiEmailClassifier` sends up to 20 emails per request to stay within the 15 RPM limit, with rate-limit (429) and high-demand (503) retries using short pauses before falling back to `RULE_BASED`.
- **Resilient fallback extraction:** the rule-based classifier fills custom columns such as `JobDetails`/`Details` with readable subject + sender text, extracts HTTP links into URL columns, and populates date columns from `receivedAt`.
- **Deduplication:** `emailMessageId` backed by a unique repository constraint prevents duplicate tracker entries across repeated syncs.
- **Token recovery:** expired Google access tokens trigger a single refresh and one retry; HTTP 403 `insufficientPermissions` surfaces an actionable re-consent hint.
- **Test coverage:** lightweight JUnit 5 unit tests for keyword matching, custom column extraction, URL parsing, and no-match behavior (no network calls or secrets).

## Local Setup
Copy the environment template and fill in your own values — never commit real credentials.

```bash
cp backend/.env.example backend/.env
cp frontend/.env.example frontend/.env
```

### Prerequisites
- Java 17+, Maven 3.9+, Node.js 18+
- PostgreSQL (local or Neon free tier)

### Backend
Configure `DATABASE_URL`, `DB_USERNAME`, `DB_PASSWORD`, `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `AES_SECRET_KEY`, and `FRONTEND_URL` in `backend/.env` (see `backend/.env.example`). Create a Google OAuth 2.0 Web client in Google Cloud Console, enable the **Gmail API**, and add `http://localhost:8080/login/oauth2/code/google` as an authorized redirect URI.

```bash
cd backend
mvn spring-boot:run
```

API: `http://localhost:8080` · Health: `GET /api/health` · Unit tests: `mvn test`

### Frontend
Set `VITE_API_URL=http://localhost:8080` in `frontend/.env`.

```bash
cd frontend
npm install
npm run dev
```

App: `http://localhost:5173`

### Deployment Notes
- **Render (Docker):** build from `backend/Dockerfile`, set the variables from `backend/.env.example`, and point `FRONTEND_URL`, `OAUTH2_SUCCESS_URL`, and `OAUTH2_FAILURE_URL` at the Netlify URL. Enable secure, `SameSite=None` session cookies for cross-site OAuth.
- **Netlify:** build `frontend/` with `npm run build`, publish `dist`, and set `VITE_API_URL` to the Render service URL. `frontend/netlify.toml` includes the SPA redirect.
- **Google OAuth:** register `https://<your-render-app>.onrender.com/login/oauth2/code/google` and include the Gmail read-only scope on the consent screen.
