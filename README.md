# QPForge

![CI](https://github.com/YOUR_USERNAME/qpforge/actions/workflows/ci.yml/badge.svg)

**Live demo:** _add your URL here_ · **Docs:** [design decisions](docs/DESIGN_DECISIONS.md) · [demo script](docs/DEMO.md) · [security policy](SECURITY.md)

AI question paper generator for school teachers and college professors.
Spring Boot 3 (Java 17) + React (Vite) + PostgreSQL, using the Google Gemini API.

Flow: Curriculum -> Materials -> Paper structure -> Generate -> Review/Edit -> Approve -> Download (PDF/DOCX)

## 1. Run on your computer (development)

You need JDK 17+, Maven, and Node 18+. The database is a local H2 file, no setup.

    # terminal 1
    cd backend
    export GEMINI_API_KEY=your-key        # PowerShell: $env:GEMINI_API_KEY="your-key"
    mvn spring-boot:run

    # terminal 2
    cd frontend
    npm install
    npm run dev

Open http://localhost:5173 and create an account. Without a Gemini key the app still works with sample questions.

## 2. Deploy (Docker, one server)

You need a server with Docker (any small VPS, 2 GB RAM is plenty) and, for HTTPS, a domain pointing at it.

    cp .env.example .env        # then edit it: DB_PASSWORD, JWT_SECRET, GEMINI_API_KEY, COOKIE_SECURE, DOMAIN
    docker compose up -d --build                     # app on http://localhost:8080 (this machine only)
    docker compose --profile https up -d --build     # public HTTPS site on https://$DOMAIN (Caddy, automatic certificate)

For a real deployment set `COOKIE_SECURE=true` and `DOMAIN=yourdomain.com` in `.env`, and open ports 80 and 443.

Other hosts (Render, Railway, Fly.io, etc.): deploy the root `Dockerfile`, add a PostgreSQL database, and set these
variables. The platform provides HTTPS; set `COOKIE_SECURE=true` and `FORWARD_HEADERS=native`.

| Variable | Meaning |
|---|---|
| `DB_URL` | `jdbc:postgresql://HOST:5432/DBNAME` (not the `postgres://` form) |
| `DB_USER`, `DB_PASSWORD` | database login |
| `JWT_SECRET` | 32+ random characters; keeps users signed in across restarts |
| `GEMINI_API_KEY` | from https://aistudio.google.com/apikey |
| `QPFORGE_MODEL` | Gemini model name (default `gemini-3.8-flash`); `QPFORGE_FALLBACK_MODEL` is optional |
| `COOKIE_SECURE` | `true` when served over HTTPS |
| `FORWARD_HEADERS` | `native` behind a trusted reverse proxy, so rate limits use real client IPs |
| `PORT` | listening port (default 8080) |

Health check: `GET /actuator/health`.
Back up: `docker compose exec db pg_dump -U qpforge qpforge > backup.sql`.
Update: pull the new code and run `docker compose up -d --build`.

## 3. What it does

- Wizard for school (board, class) and college (university, regulation, degree, department, semester), unit weightage,
  PDF/text uploads, ready-made templates, and a live marks check (questions shown vs. answered vs. maximum marks).
- AI generation grounded in the chosen materials: whole textbooks are split into passages and the most relevant ones
  (BM25 ranking) are retrieved for each unit, so every selected book can be used, not just its first pages.
  Questions are written unit by unit in small batches so the weightage is exact, near-duplicates are dropped
  (works for Tamil, Hindi and other scripts), each question carries a source (file and page), and progress is live.
- Editor: edit, add, delete and reorder questions and sections; change marks, type, difficulty, Bloom level and unit;
  AI assistant that changes only the question you pick (you accept or discard); answer key and marking scheme.
- Checks after every change: marks maths, difficulty and unit mix, duplicates. Version history with compare and restore.
- Question bank. Approval gate, then PDF or DOCX download (and answer key).

## 4. Security

- BCrypt passwords (cost 12, 10+ characters), account lock after 5 wrong passwords, sign out everywhere.
- 15-minute access token kept in memory; 7-day refresh token in an HttpOnly SameSite=Strict cookie, stored hashed,
  rotated on every use, with reuse detection.
- Every paper, file and question-bank entry belongs to one user; others get "not found".
- Per-IP rate limits (sign-in 10/min, AI 12/min, rest 300/min), size limits on papers and AI requests.
- Upload checks (PDF/TXT/MD only, content verified, clean file names, 50 MB cap, 100 files per user).
- Uploaded text is treated as untrusted in AI prompts. Security headers (CSP, frame deny, no-referrer, HSTS over HTTPS),
  generic error messages (details only in server logs), container runs as a non-root user, database not exposed publicly.

## 5. Troubleshooting AI

| Message | What to do |
|---|---|
| "Google's AI service is busy right now" | Temporary overload at Google. The server already retries and tries other Flash models; wait a few minutes. |
| "Google rejected the API key" | Check `GEMINI_API_KEY` and that the Gemini API is enabled for that key. |
| "No AI model is available for this key" | Set `QPFORGE_MODEL` to a model listed in Google AI Studio. |
| "This feature needs an AI key" | `GEMINI_API_KEY` is not set on the server. |

## 6. Tests, CI and releases

    cd backend && mvn verify        # unit tests: marks validation, duplicate detection, passage retrieval,
                                    # unit allocation, login lockout and refresh-token rotation
    cd frontend && npm run build

GitHub Actions (`.github/workflows/ci.yml`) builds and tests the backend, builds the frontend, and builds the Docker
image; on every push to `main` it publishes the image to GitHub Container Registry
(`ghcr.io/<your-user>/qpforge:latest`). To run that image on a server: set `APP_IMAGE=ghcr.io/<your-user>/qpforge:latest`
in `.env`, then `docker compose pull app && docker compose up -d`. Dependabot keeps dependencies up to date.
The container has a health check on `/actuator/health`.

## 7. Publish to GitHub

    git init
    git add .
    git status                       # check that .env and backend/data are NOT listed
    git commit -m "Initial commit: QPForge"
    git branch -M main
    git remote add origin https://github.com/YOUR_USERNAME/qpforge.git
    git push -u origin main

Then replace `YOUR_USERNAME` in this README, add screenshots to `docs/screenshots/`, and put your live URL at the top.

## Not included

Email verification and password reset (need an email provider), admin roles, OCR for scanned PDFs, Flyway migrations,
and shared job and rate-limit storage for several servers (see `docs/DESIGN_DECISIONS.md` for how each would be added).
Test coverage so far is unit tests only; there are no browser or full-stack integration tests yet.
