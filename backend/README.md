# Daily Checker Backend

## Local run
1. Copy `backend/.env` values into your shell/IDE environment (or use your IDE env-file support). Keep `.env` local; it is gitignored.
2. Set a real `AES_SECRET_KEY` (base64-encoded 32 bytes recommended for AES-256).
3. Run:

```powershell
cd backend
mvn spring-boot:run
```

## Required env vars
- `DATABASE_URL` (JDBC Postgres URL, SSL required for Neon)
- `DB_USERNAME`
- `DB_PASSWORD`
- `AES_SECRET_KEY`
- `GOOGLE_CLIENT_ID` / `GOOGLE_CLIENT_SECRET` (Phase 2)
- `FRONTEND_URL` / `OAUTH2_SUCCESS_URL`
