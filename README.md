# Campus Placement Portal

A full-stack placement management system for a college Training & Placement Office (TPO):
students build a profile, discover jobs they are eligible for and track their applications;
the placement cell manages students, companies, job drives, applications, offers and notices
from one dashboard.

- **Repository:** https://github.com/Sarvesh1502/Java_full_stack
- **Stack:** Angular 19 · Java 17 · Spring Boot 3.3 · Spring Security + JWT · Spring Data JPA · PostgreSQL (production) · H2 (local)
- **Deployment target:** Render free plan (Blueprint in `render.yaml`)

> **Live links:** fill these in after you deploy (see the guide, Part D/E).
> - Frontend: `https://<your-frontend>.onrender.com`
> - Backend API: `https://<your-backend>.onrender.com/api` · health: `/api/health`

---

## 1. Problem statement

Placement work in many colleges runs on spreadsheets, e-mail threads and notice boards.
Students miss drives they were eligible for, apply to ones they are not eligible for,
and have no single view of where their applications stand. The placement officer
re-checks CGPA/backlog/branch criteria by hand, chases status updates and compiles
statistics manually at the end of the season.

## 2. Objectives

1. One portal for students and the placement cell, with role-based access.
2. Automatic, server-side eligibility checks (CGPA, backlogs, branch, graduation year, deadline).
3. Transparent application tracking: APPLIED → SHORTLISTED → INTERVIEW → OFFERED / REJECTED.
4. Recording of placements (package, offer and joining dates) and live statistics.
5. Bulk onboarding of students from CSV, and skill-based job recommendations.
6. Deployable for free, with secrets kept out of source control.

## 3. Features

| Module | Student | TPO (placement officer) |
|---|---|---|
| Authentication | Self-register, log in/out, JWT session with expiry handling | Log in (account created by admin bootstrap or another TPO) |
| Student management | View/edit own phone, skills, resume link | Add, edit, delete, search & filter students; CSV bulk import |
| Companies | Browse | Add, edit, delete |
| Jobs | Browse, search, filter by branch, apply | Create/edit/delete postings with package, deadline, skills, eligibility |
| Eligibility | Clear reasons when not eligible | Criteria: min CGPA, max backlogs, branches, graduation year |
| Applications | Apply, track status, withdraw (while APPLIED/SHORTLISTED) | View all, update status, record placement |
| Placements | View placement board | Record/edit/delete placements |
| Dashboard | – | Totals, status breakdown, placement rate, avg/highest package, by company/branch |
| Notices | Read announcements (home page + Notices) | Publish/delete announcements |
| Recommendations | "For You" page: ranked jobs with matched/missing skills | View for any student |
| Job Opportunities | Feed with search, filters (location, skill, type), sort (latest / most liked / deadline), like/unlike, Apply now | Publish, edit, delete any post; create company recruiter logins |
| Company accounts | – | Recruiters publish and manage their own company's posts and like posts |

Security highlights: BCrypt password hashing, stateless JWT, role checks in Spring Security
**and** ownership checks in the service layer, JSON 401/403 responses, no stack traces in
errors, CORS restricted to configured origins, mandatory strong `JWT_SECRET`.

## 4. Architecture

```text
 Browser ──► Angular 19 SPA (static site)
              • standalone components, router + guards
              • HTTP interceptor adds "Authorization: Bearer <JWT>"
                   │  JSON over HTTPS  (/api/**)
                   ▼
            Spring Boot 3 REST API (Docker web service)
              Controller ─► Service (business rules, ownership) ─► Repository (Spring Data JPA)
              Spring Security filter chain + JwtAuthFilter + @PreAuthorize
              GlobalExceptionHandler (uniform JSON errors)
                   │  JDBC (HikariCP)
                   ▼
            PostgreSQL (Render)        ── or ──   H2 in-memory (local "dev" profile)
```

Data model: `User (email, BCrypt password, role, studentId)` · `Student` · `Company` ·
`Job (→ Company, eligibility, skills)` · `JobApplication (→ Student, → Job, status; unique per student+job)` ·
`Placement (→ JobApplication, package, dates)` · `Notice`.

## 5. Folder structure

```text
Java_full_stack/
├── backend/                     Spring Boot API
│   ├── Dockerfile               multi-stage build, non-root, JVM sized for 512 MB
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/campusplacement/portal/
│       │   ├── config/          SecurityConfig, AdminBootstrap, JacksonConfig
│       │   ├── controller/      REST endpoints (/api/**)
│       │   ├── dto/             request/response objects with validation
│       │   ├── entity/          JPA entities
│       │   ├── exception/       custom exceptions + GlobalExceptionHandler
│       │   ├── repository/      Spring Data JPA repositories
│       │   ├── security/        JwtService, JwtAuthFilter, CurrentUser
│       │   └── service/         business logic (eligibility, CSV import, recommendations, dashboard)
│       ├── main/resources/      application.properties (Postgres), application-dev.properties (H2)
│       └── test/java/...        unit + MockMvc integration tests
├── frontend/                    Angular 19 app
│   ├── scripts/set-api-url.js   writes the production API URL at build time
│   ├── src/app/core/            models, services, guards, interceptor
│   ├── src/app/features/        auth, dashboard, students, companies, jobs, applications, placements, notices, home
│   ├── src/app/shared/          header, dialogs, spinner, shared styles
│   ├── src/environments/        environment.ts (local), environment.prod.ts (production)
│   ├── Dockerfile, nginx.conf   optional container hosting
├── scripts/
│   ├── seed.py                  loads demo data through the API
│   └── sample-students.csv      example file for CSV import (includes one invalid row on purpose)
├── docs/history/                original author's deployment log (reference only)
├── render.yaml                  Render Blueprint (DB + backend + frontend, free plans)
├── README.md
├── COMPLETE_SETUP_AND_DEPLOYMENT_GUIDE.md
├── API_DOCUMENTATION.md
├── TEST_REPORT.md
├── DEPLOYMENT_CHECKLIST.md
└── CHANGELOG_AND_ARCHITECTURE.md
```

## 6. Screenshots

Add your own screenshots to `docs/screenshots/` after running the app and reference them here:

| Screen | File |
|---|---|
| Home / overview | `docs/screenshots/home.png` |
| Student registration & login | `docs/screenshots/login.png` |
| Jobs list with eligibility & apply | `docs/screenshots/jobs.png` |
| "For You" recommendations | `docs/screenshots/recommendations.png` |
| TPO dashboard | `docs/screenshots/dashboard.png` |
| Applications (TPO status update) | `docs/screenshots/applications.png` |

## 7. Run locally (quick start)

Prerequisites: Java 17, Maven 3.9+, Node.js 20.19+ (22 LTS recommended), Git.
Full beginner instructions (Windows PowerShell included) are in
**`COMPLETE_SETUP_AND_DEPLOYMENT_GUIDE.md`**.

```bash
git clone https://github.com/Sarvesh1502/Java_full_stack.git
cd Java_full_stack

# Terminal 1 — backend on http://localhost:8080 with in-memory H2
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=dev
# PowerShell: mvn spring-boot:run "-Dspring-boot.run.profiles=dev"

# Terminal 2 — frontend on http://localhost:4200
cd frontend
npm ci
npm start
```

Log in as the demo placement officer **tpo@demo.edu / password123** (created automatically
by the `dev` profile only), or register a student account. Optional demo data:

```bash
python scripts/seed.py http://localhost:8080
```

Run the tests:

```bash
cd backend  && mvn test
cd frontend && npm test -- --watch=false --browsers=ChromeHeadless
cd frontend && npm run build -- --configuration production
```

## 8. Deployment

Render free plan via the Blueprint in `render.yaml` (PostgreSQL + Docker backend + static
Angular site). Required backend variables: `DB_HOST`, `DB_PORT`, `DB_NAME`,
`DATABASE_USERNAME`, `DATABASE_PASSWORD` (all wired from the database automatically),
`JWT_SECRET` (generated automatically), `CORS_ALLOWED_ORIGINS`, `TPO_ADMIN_EMAIL`,
`TPO_ADMIN_PASSWORD`. Frontend: `API_BASE_URL`.

Free-tier facts to know: the backend sleeps after 15 minutes without traffic (first request
then takes about a minute), and a **free Render PostgreSQL database expires 30 days after
creation** (14-day grace period to upgrade before deletion). See the guide, Part D, for
alternatives such as a free Neon or Supabase Postgres.

## 9. Documentation

- `COMPLETE_SETUP_AND_DEPLOYMENT_GUIDE.md` — install, run, push to GitHub, deploy on Render, test, troubleshoot
- `API_DOCUMENTATION.md` — every endpoint, roles, request/response examples, errors
- `TEST_REPORT.md` — what was tested, how, and what still has to be run on your machine
- `DEPLOYMENT_CHECKLIST.md` — tick-box list before and after deploying
- `CHANGELOG_AND_ARCHITECTURE.md` — change history and design notes

## 10. Credits

Based on the open-source Campus Placement Portal by its original author, extended,
security-hardened and documented for the REVA University Java Full Stack course project.
