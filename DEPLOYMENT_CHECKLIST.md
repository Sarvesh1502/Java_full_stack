# Deployment Checklist

Campus Placement Portal → https://github.com/Sarvesh1502/Java_full_stack → Render (free plan)

Tick each box in order. Details for every step are in `COMPLETE_SETUP_AND_DEPLOYMENT_GUIDE.md`.

## 1. GitHub readiness

- [ ] `git remote -v` shows `https://github.com/Sarvesh1502/Java_full_stack.git` (not the original author's repository)
- [ ] `git status` is clean (everything committed)
- [ ] No secrets committed: no `.env` files, no real passwords/tokens in `application*.properties`, `render.yaml` or code (`git grep -i "password="` shows only `${...}` placeholders and the dev-profile demo value)
- [ ] `node_modules/`, `target/`, `dist/`, `.angular/` are not committed
- [ ] `git push` succeeded and `git ls-remote origin main` = `git log -1 --format=%H`
- [ ] On github.com you can see `backend/`, `frontend/`, `render.yaml`, `README.md` on branch `main`

## 2. Backend readiness

- [ ] `cd backend && mvn clean package` succeeds on your machine
- [ ] `mvn test` passes (unit + integration tests)
- [ ] Local run with `-Dspring-boot.run.profiles=dev` starts and `/api/health` returns `UP`
- [ ] `backend/Dockerfile` present; `server.port=${PORT:8080}` and `server.address=0.0.0.0` in `application.properties`
- [ ] Health endpoint `/api/health` is public and returns 200
- [ ] `spring.jpa.hibernate.ddl-auto` is `update` (never `create`/`create-drop` in production)

## 3. Database readiness

- [ ] A PostgreSQL database exists (Render free `placement-db`, or Neon)
- [ ] Backend and Render DB are in the **same region** (for the internal hostname)
- [ ] `DB_HOST`, `DB_PORT`, `DB_NAME`, `DATABASE_USERNAME`, `DATABASE_PASSWORD` set on the backend (automatic with the Blueprint)
- [ ] External provider only: `DB_PARAMS=?sslmode=require`
- [ ] Calendar reminder set for **day 25** after creating a free Render DB (expires on day 30): back up with `pg_dump` or move to Neon

## 4. Frontend readiness

- [ ] `cd frontend && npm ci && npm run build -- --configuration production` succeeds locally
- [ ] `npm test -- --watch=false --browsers=ChromeHeadless` passes
- [ ] `API_BASE_URL` on the Render static site = `https://<backend>.onrender.com/api`
- [ ] Rewrite rule `/*` → `/index.html` exists (refreshing `/jobs` must not 404)

## 5. Render readiness

- [ ] Render account created and GitHub connected with access to `Java_full_stack`
- [ ] Blueprint applied from `render.yaml` (or services created manually per guide D8/E3)
- [ ] Every service shows plan **Free**; no paid add-ons selected
- [ ] Backend environment variables:
  - [ ] `JWT_SECRET` (generated, 32+ chars)
  - [ ] `CORS_ALLOWED_ORIGINS` = exact frontend URL, `https://`, no trailing slash
  - [ ] `TPO_ADMIN_EMAIL` and `TPO_ADMIN_PASSWORD` (8+ chars) — saved in a password manager
  - [ ] `SPRING_PROFILES_ACTIVE` is **not** set to `dev`
- [ ] Health check path is `/api/health`
- [ ] Backend logs show `Started PortalApplication` and `TPO bootstrap: created placement-officer account ...`

## 6. Final verification (on the live URLs)

- [ ] `https://<backend>/api/health` → `{"status":"UP","database":"UP"}`
- [ ] `https://<backend>/api/students` without login → **401**
- [ ] Frontend home shows **API status: Connected**
- [ ] TPO login works and lands on the Dashboard
- [ ] Add a company and a job; they appear in the lists
- [ ] Import `scripts/sample-students.csv` → 4 imported, 1 skipped
- [ ] Register a student; apply to a job; second apply is blocked
- [ ] TPO changes the application status and records a placement; Dashboard numbers update
- [ ] TPO publishes a notice; it appears on the Home page for everyone
- [ ] Browser DevTools console shows no CORS errors
- [ ] Live URLs written into `README.md` (section "Live links") and pushed
- [ ] Screenshots added to `docs/screenshots/` (optional, for the report)

## 7. Before a demo / viva

- [ ] Open `/api/health` 1–2 minutes before presenting (free backend may be asleep)
- [ ] Database is still within its 30-day free period
- [ ] Demo logins written down (TPO + one student)
