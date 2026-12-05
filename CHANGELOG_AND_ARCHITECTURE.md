# Campus Placement Portal — Improvement & Architecture Report

**Project:** Campus Placement Portal  
**Scope:** UI/UX refinement, responsive navigation, frontend tests, package cleanup, and developer documentation.  
**Architecture retained:** Angular 19 frontend → Spring Boot 3 REST API → Postgres/H2 database.

## 00. 2026-12-05: Security hardening, completion and handover to Java_full_stack

Imported into **https://github.com/Sarvesh1502/Java_full_stack**. Summary (details in
`TEST_REPORT.md`, API rules in `API_DOCUMENTATION.md`):

- **Fixed privilege escalation:** anyone could self-register as TPO (role came from the
  request body). Public registration now creates STUDENT accounts only; the first TPO is
  created at startup from `TPO_ADMIN_EMAIL` / `TPO_ADMIN_PASSWORD`; further TPOs can only be
  created by a logged-in TPO.
- **Fixed profile takeover:** registration could link to *any* student id from a public
  dropdown that also leaked every student's name and email. Linking now happens only when
  the profile's email equals the account email.
- **Ownership checks:** students can only read/edit their own profile, recommendations and
  applications; they can no longer apply or withdraw on behalf of another student.
  Student data, applications, placements and dashboard are no longer public.
- **JSON 401/403** responses, more exception handlers (no stack traces), DTO size/range
  validation, JWT secret is mandatory (≥32 chars) instead of a weak default.
- **Business rules:** application deadline enforced; detailed eligibility reasons;
  withdraw only while APPLIED/SHORTLISTED; placement date and status checks; roll-number
  uniqueness; blank roll numbers stored as NULL (previously broke the unique constraint).
- **CSV import:** quoted fields, header check, email/number/range validation, duplicate
  detection inside the file, and each row saved independently so bad rows never roll back
  good ones.
- **Recommendations:** score = share of the job's required skills the student has;
  expired jobs excluded; matched/missing skills and ineligibility reasons returned.
- **Dashboard:** placement rate, placed students, average/highest package, open jobs,
  placements by company and by branch.
- **Frontend:** student-only registration with password confirmation; role-aware
  navigation; *My Profile* (students edit skills/phone/resume) and *For You*
  (recommendations) pages; session-expiry handling; closed-job state; wildcard route.
- **Deployment:** Render Blueprint now provisions DB + backend + static frontend; health
  check validates the DB; Docker image runs as non-root with JVM sized for 512 MB;
  frontend API URL injected at build time via `API_BASE_URL`; CORS restricted to configured
  origins (removed `*.vercel.app` / `*.up.railway.app` wildcards).
- **Tests:** backend unit + MockMvc integration tests added under `backend/src/test`.

## 0. 2026-10-29: Railway → Render migration (original author)

The original Railway deployment had gone dark (trial expired, all services down
since 2026-08-28) — migrated to Render, which meant switching the production
database from MySQL to Postgres (Render's free managed-DB tier). Along the way,
fixed two real pre-existing bugs that only surfaced under a production build:
a missing `@angular/animations` dependency (`provideAnimationsAsync()` was wired
up in `app.config.ts` but the package was never added), and a component-scoped
Google Fonts `@import` that both render-blocked and tripped Angular's CSS budget
check. Full details, including the actual error output, in `docs/history/ORIGINAL_AUTHOR_DEPLOYMENT_LOG.md`.

## 1. Summary of changes

### User interface
- Rebuilt the home screen as a placement-oriented dashboard rather than a basic list of links.
- Added a clearer primary call to action for exploring jobs and a contextual action for logged-in students.
- Added a connection-status indicator for the backend health endpoint.
- Added six visually distinct module cards: jobs, students, companies, applications, placements and notices; TPO users also see the operations dashboard.
- Redesigned latest placement notices with dates and an empty/unavailable state.
- Applied a consistent evergreen/neutral visual system, stronger typographic hierarchy, responsive cards, hover states and accessible focus rings.
- Restructured navigation to reduce header clutter on desktop and provide an expandable mobile menu.
- Exposed the menu state to assistive technology using `aria-expanded`, `aria-controls` and accessible labels.
- Added reduced-motion support.

### Maintainability and QA
- Replaced stale Angular starter assertions (`Hello, frontend`) with tests for the actual application shell.
- Added header tests for initial closed state, open/close behavior and key navigation links.
- Updated developer setup/build/test instructions and documented the local health endpoint.
- Removed `node_modules`, `.angular`, `.git`, compiled `backend/target`, and macOS ZIP metadata from the distributable package. These are regenerated locally and should not be shipped as source.

## 2. Architecture

```text
Browser
  |
  | Angular 19 SPA (port 4200)
  | - Standalone UI components
  | - Angular Router + route guards
  | - Core services (HTTP/API calls)
  | - Auth interceptor (JWT Bearer token)
  | - Feature modules: auth, students, companies, jobs,
  |   applications, placements, notices, dashboard
  |
  | JSON over HTTP; Authorization: Bearer <JWT> when signed in
  v
Spring Boot 3 REST API (port 8080, /api)
  |
  | Controllers
  |   -> DTO validation
  |   -> Service/business rules
  |   -> Spring Data JPA repositories
  |   -> JPA entities
  |
  | Spring Security + JWT filter + role checks
  v
Database
  +-- Postgres (persistent/production)
  +-- H2 in-memory (local dev profile; reset on restart)
```

### Frontend structure
- `frontend/src/app/features/`: functional screens and workflows.
- `frontend/src/app/core/models/`: typed API/data models.
- `frontend/src/app/core/services/`: API access, authentication, notifications and confirmation handling.
- `frontend/src/app/core/guards/`: frontend navigation guards for authenticated and TPO routes.
- `frontend/src/app/core/interceptors/`: JWT request interceptor.
- `frontend/src/app/shared/components/`: reusable header, dialogs and loading indicators.
- `frontend/src/environments/`: local and production API base URLs.

### Backend structure
- `backend/src/main/java/com/campusplacement/portal/controller/`: REST endpoints.
- `service/`: business logic such as eligibility and placement/application workflows.
- `repository/`: Spring Data JPA database access.
- `entity/`: persisted domain entities.
- `dto/`: validation and API response/request models.
- `security/` and `config/`: JWT authentication, Spring Security and CORS.
- `exception/`: consistent API exception handling.

### Key design decisions retained
- DTOs separate external API payloads from database entities.
- Eligibility checks and duplicate-application rules are enforced server-side; frontend hiding alone is not treated as authorization.
- JWT authentication is attached by an Angular HTTP interceptor.
- Route guards improve navigation UX but do not replace backend authorization.
- H2 makes local development possible without installing Postgres. Its data is ephemeral.

## 3. User journey

1. Visitor opens the portal and sees job discovery, core modules and current placement notices.
2. Visitor browses jobs, companies and notices (student data requires login).
3. A student signs up or logs in, completes a profile if needed, and applies to eligible jobs.
4. A student tracks application state and views recommendations.
5. A TPO manages student/company/job records, posts notices, reviews applications, records offers/placements and uses the dashboard.
6. The API health indicator communicates whether the backend responds; the app shows an unavailable status rather than implying successful connectivity.

## 4. Run commands

### Requirements
- Node.js 20.19+ (Node 22 LTS recommended)
- Java 17
- Maven 3.9+
- Optional: Python 3.10+ for demo-data seeding
- Chromium/Chrome for the default Angular/Karma test runner

### Start backend (Terminal 1)
```bash
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```
The dev profile uses H2 in memory. Backend API: `http://localhost:8080/api`; health check: `http://localhost:8080/api/health`.

### Start frontend (Terminal 2)
```bash
cd frontend
npm ci
npm start
```
Open `http://localhost:4200`.

### Production build
```bash
cd frontend
npm ci
npm run build
```

### Frontend unit tests
```bash
cd frontend
npm ci
npm test -- --watch=false
```

### Use Postgres instead of H2
Configure `DB_HOST`/`DB_PORT`/`DB_NAME`, `DATABASE_USERNAME` and `DATABASE_PASSWORD` (or supported `DB_USERNAME`/`DB_PASSWORD`) for the backend, then start without the `dev` profile:
```bash
cd backend
mvn spring-boot:run
```

### Optional demo data
Use the included seed script only against the API/database you intend to populate:
```bash
python3 scripts/seed.py http://localhost:8080
```
Review the script and its expectations before running it against a non-demo database.

## 5. Test report and limits

See `TEST_REPORT.md` (current). Historical note from the earlier UI pass: that environment did not have Maven installed. The uploaded `node_modules` folder contained no installed files, and `npm ci` could not complete because package-registry downloads were not available in this execution window. Therefore Angular compilation and Karma tests could not truthfully be reported as passing here. Re-run the documented commands on a machine with network access to install dependencies and execute the complete build/test suite.

## 6. Out of scope (of the earlier UI pass; superseded by section 00 above)

- (Superseded 2026-10-29: the app has since been deployed and smoke-tested live on Render — see `docs/history/ORIGINAL_AUTHOR_DEPLOYMENT_LOG.md`.)
