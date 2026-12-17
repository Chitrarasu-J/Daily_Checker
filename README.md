# Daily Checker

Automated, domain-isolated email classification and custom tracker dashboard.

- **Backend:** Java 17, Spring Boot 3, Spring Security OAuth2 (Google), JPA/Hibernate, PostgreSQL (Neon)
- **Frontend:** React (Vite) + Tailwind CSS + Axios
- **AI:** Bring-your-own Gemini API key (verified before save, stored encrypted) with rule-based fallback

## What it does
1. Sign in with Google (Gmail read-only, offline access).
2. Add your Gemini API key (or use keyword fallback).
3. Create custom tracker tables (name, description, columns, empty message, fallback keywords).
4. Daily Checker syncs the last 24h of Gmail at your chosen time, classifies emails into your tables, extracts the columns you defined, and dedupes by message ID.
5. Entries auto-clear at your configured clear time.

## Project structure
```
backend/    Spring Boot API (Render/Docker)
frontend/   React + Vite app (Netlify)
```

## Backend setup (local)

### Prerequisites
- Java 17+
- Maven 3.9+
- PostgreSQL (or a Neon database)

### Configure
1. Copy env template and fill values:
   ```bash
   cp backend/.env.example backend/.env
   ```
2. Create a Google OAuth 2.0 Web client in [Google Cloud Console](https://console.cloud.google.com/apis/credentials).
   - Enable **Gmail API**.
   - Authorized redirect URI: `http://localhost:8080/login/oauth2/code/google`
   - For production add: `https://<your-render-app>.onrender.com/login/oauth2/code/google`
3. Export env vars (or use your IDE run config). Minimum:
   - `DATABASE_URL` (e.g. `jdbc:postgresql://localhost:5432/dailychecker`)
   - `DB_USERNAME`, `DB_PASSWORD`
   - `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`
   - `AES_SECRET_KEY` (long random secret, used to encrypt tokens/keys at rest)
   - `FRONTEND_URL` (`http://localhost:5173` for local)

### Run
```bash
cd backend
mvn spring-boot:run
```
API runs on `http://localhost:8080`. Health: `GET /api/health`.

## Frontend setup (local)
```bash
cd frontend
npm install
cp .env.example .env
npm run dev
```
App runs on `http://localhost:5173`.

## Key API endpoints
- `GET /api/health` — health check
- `GET /api/auth/me` — current user + connection status
- `PUT /api/settings/schedule` — update sync/clear time + timezone
- `POST /api/settings/gemini-key` — verify & save Gemini key (encrypted)
- `GET/POST/PUT/DELETE /api/trackers` — tracker table CRUD
- `GET /api/trackers/{id}/entries` — entries for a table
- `POST /api/sync/now` — manual sync for the logged-in user

## Deployment

### Backend on Render (Docker)
1. Push repo to GitHub.
2. Create a new **Web Service** on Render pointing to `backend/` (Docker).
3. Set environment variables from `backend/.env.example`:
   - `DATABASE_URL` = `jdbc:postgresql://<neon-host>/<db>?sslmode=require`
   - `DB_USERNAME`, `DB_PASSWORD`
   - `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`
   - `AES_SECRET_KEY`
   - `FRONTEND_URL` = `https://<your-site>.netlify.app`
   - `OAUTH2_SUCCESS_URL` = `https://<your-site>.netlify.app/dashboard`
   - `OAUTH2_FAILURE_URL` = `https://<your-site>.netlify.app/?error=oauth`
   - `SESSION_COOKIE_SAME_SITE` = `none`
   - `SESSION_COOKIE_SECURE` = `true`
 4. Render will build using `backend/Dockerfile`. Health check path: `/api/health`.

### Frontend on Netlify
1. Create a new Netlify site from the `frontend/` directory.
2. Build command: `npm run build` — Publish directory: `dist` (also in `netlify.toml`).
3. Env var: `VITE_API_URL=https://<your-render-app>.onrender.com`
4. `frontend/netlify.toml` includes the SPA redirect (`/* -> /index.html`).

### Post-deploy Google OAuth
- Add the production redirect URI in Google Cloud Console:
  `https://<your-render-app>.onrender.com/login/oauth2/code/google`
- Ensure the OAuth consent screen includes the Gmail readonly scope.

## Security notes
- `googleAccessToken`, `googleRefreshToken`, and `geminiApiKey` are encrypted at rest with AES-256-GCM via a JPA `AttributeConverter` (`AES_SECRET_KEY`).
- Gmail scope is read-only (`gmail.readonly`). The app never sends or modifies email.
- Never commit real secrets. Use `.env` / platform env vars.

## Notes
- The scheduler runs every minute and triggers sync/clear when a user's local time matches their configured times (per-user timezone).
- Gemini classification uses `gemini-2.5-flash` with JSON response mode; if it fails, the sync falls back to rule-based keyword matching for that run.
- For production behind Render's proxy, session cookies should be secure; Spring is configured with `server.forward-headers-strategy=framework`. If you use cross-site frontend/backend domains, also set `server.servlet.session.cookie.same-site=none` and `server.servlet.session.cookie.secure=true` in production.
