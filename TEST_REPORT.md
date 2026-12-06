# Test Report

Campus Placement Portal — https://github.com/Sarvesh1502/Java_full_stack
Report date: 5 December 2026

## 00. Job opportunity posts & likes — 6 December 2026

Maven Central and the npm registry are still blocked in this sandbox, so **`mvn test`, `ng build`
and `ng test` were NOT RUN here**. What was executed:

| Check | Result |
|---|---|
| Parse all 73 backend Java files | 0 syntax errors |
| Dependency-free `javac` of all main sources | only unresolved Spring/JPA library symbols; no unresolved project symbol |
| Compile entities, all DTOs, all repositories and 8 services (incl. `OpportunityService`, `AuthService`) with `--release 17` against minimal annotation/interface stand-ins | 0 errors |
| Scenario harness on the real `OpportunityService` + `AuthService` (in-memory repositories) | **34 / 34 PASS**: company-account creation rules; student 403 / anonymous 401 on create/edit/delete; company limited to own company; TPO manages all; validation of deadline/company; like idempotency, unlike no-op, counts, per-viewer `likedByMe`/`canManage`; feed uses 6 repository calls for 2 posts and for 52 posts (no N+1); delete blocked when applications exist; likes removed with post |
| Regression harnesses from 5 Dec on the changed code | 25 / 25 and 28 / 28 PASS |
| PostgreSQL 16 copy of production (old schema + demo seed) → apply Hibernate's additive DDL | demo jobs kept; new columns NULL on old rows; user rows unchanged (fingerprint identical) |
| Same DB: insert a COMPANY user **before** the migration | fails on `users_role_check` (reproduces the production problem) |
| Run the migration SQL taken verbatim from `RoleConstraintMigration.java`, twice | 1st run replaces the check (STUDENT, TPO, COMPANY); 2nd run "up to date"; COMPANY insert works; invalid role still rejected |
| Duplicate like insert in PostgreSQL | rejected by `uk_job_likes_job_user` |
| Delete a liked job | its likes removed (ON DELETE CASCADE) |
| Demo-data validation after the change | 14 / 14 PASS |
| Parse 59 frontend TS/JS files; template `@if/@for` brace balance | 0 errors; all balanced |

Tests added for your machine: `OpportunityIntegrationTest` (MockMvc, H2: roles, 401/403/404/400,
likes, counts after refresh, `/api/jobs` unchanged and not leaking emails, delete with likes),
`opportunity-feed.component.spec.ts` (render order, search/filters, sort, like/unlike, visitor
redirect, role-based buttons), and updated `header.component.spec.ts` (company navigation).

Also fixed: the `'**'` catch-all route was declared before `dashboard`, which made `/dashboard`
unreachable (TPO login redirect landed on the home page).

## 0. Production login fix — 5 December 2026

Symptom: login on https://campus-placement-frontend-ckn2.onrender.com stuck on "Logging in...", request *Pending*.

| Check (executed in the user's Chrome / this sandbox) | Result |
|---|---|
| API URL inside the deployed `main-4KDWZNB3.js` | `https://campus-placement-backend.onrender.com/api?utm_source=chatgpt.com/api` — wrong host + tracking tag → **root cause 1** |
| Login POST to that URL | no response within 30 s (hangs) |
| `GET https://campus-placement-backend-411t.onrender.com/api/health` opened directly | 200 `{"status":"UP","database":"UP"}` |
| Same backend called from the frontend origin (health, jobs, login) | fails in ~300 ms, Chrome: `CORS (MissingAllowOriginHeader)` → **root cause 2** |
| Backend called same-origin: login with unknown user / invalid body / bad JSON | 401 / 400 / 400 JSON in 0.3–1.2 s (DB lookup works) |
| Same-origin: register as TPO anonymously; GET students/dashboard/applications; GET jobs/notices | 403; 401; 200 |
| `normalizeOrigin` (exact method source) — 12 cases incl. `?utm_source`, trailing slash, quotes, path, case | 12/12 PASS |
| `set-api-url.js` — 10 inputs incl. the bad production value | bad values exit 1 with message; good values produce `https://...-411t.onrender.com/api` |
| Syntax: 64 Java files, 52 TS/JS files | 0 errors |
| `mvn clean test`, `npm test`, `ng build` | **NOT RUN** — Maven Central and npm registry blocked in this sandbox |

## 1. Read this first: what could and could not be run

The work was done in a sandbox where **GitHub was reachable but Maven Central, the npm
registry and Docker Hub were blocked** (the network proxy refused them). Because of that:

- `mvn package` / `mvn test` / `mvn spring-boot:run` **could not be executed** (no Spring Boot, Hibernate, H2 or PostgreSQL jars could be downloaded).
- `npm ci`, `ng build` and `ng test` **could not be executed** (no Angular packages).
- `docker build` and a Render deployment **could not be executed**.

Instead of claiming those passed, this report separates:

- **Section 3 — Executed here:** real commands with real output.
- **Section 4 — Ready to run on your machine:** the automated tests added to the project and the exact commands. Status is **NOT RUN** until you run them.
- **Section 5 — Functional checklist (20 areas):** each area mapped to the evidence that exists.

Nothing in this report is marked PASS unless it was actually executed.

## 2. Environment used

| Tool | Version |
|---|---|
| JDK (javac / java) | OpenJDK 21.0.13 — code also compiled with `--release 17` |
| Node.js | 22.23 |
| TypeScript (parser only) | 6.0.2 |
| Python | 3.13 |
| Maven, Angular CLI, Docker registry | unavailable (network blocked) |

## 3. Tests executed in this environment

### 3.1 Static checks

| # | Test | Expected | Actual | Status |
|---|---|---|---|---|
| S1 | Parse all 63 backend Java files (main + test) with the JDK compiler's parser | 0 syntax errors | 0 syntax errors | PASS |
| S2 | Full `javac` of all backend sources *without* dependencies, then inspect remaining errors | Only "package does not exist / cannot find symbol" for Spring/JPA/JJWT types; no unresolved symbol inside project code | 807 errors, all caused by the missing external libraries; **no unresolved method or field of a project class** | PASS (partial check) |
| S3 | Compile entities, all DTOs, all repositories, `JobService`, `StudentService`, `RecommendationService`, `AuthService`, `ApplicationService`, `PlacementService`, `DashboardService`, `CurrentUser` with `javac --release 17` against minimal stand-ins for the JPA/validation/Spring annotations and Spring Security interfaces | Compiles with 0 errors | 0 errors | PASS |
| S4 | Parse all 51 frontend TypeScript/JavaScript files (app, specs, environments, `scripts/set-api-url.js`) with the TypeScript parser | 0 syntax errors | 0 syntax errors | PASS |
| S5 | Angular templates: `{` / `}` balance of `@if/@for/@else` blocks in all `.html` templates | Balanced | All balanced | PASS (partial check) |
| S6 | `render.yaml` parsed as YAML | Valid; 1 DB + 2 services | Valid: `placement-db`, `campus-placement-backend` (docker, free), `campus-placement-frontend` (static) | PASS |
| S7 | `python -m py_compile scripts/seed.py` | Compiles | Compiles | PASS |
| S8 | `API_BASE_URL=https://x.onrender.com node scripts/set-api-url.js` | Writes `apiBaseUrl: 'https://x.onrender.com/api'` | Exactly that | PASS |
| S9 | Search sources/docs for hard-coded secrets and old deployment URLs | None in code/config | Only the dev-profile demo values (documented as dev-only); old author URLs only in `docs/history/` | PASS |

### 3.2 Business-logic scenarios executed on the real service classes

The real service classes from `backend/src/main/java` (not copies) were compiled as in S3 and
driven by two harness programs using in-memory fake repositories and a fake security context.

| # | Scenario | Expected | Actual | Status |
|---|---|---|---|---|
| B1 | Student meets all criteria | eligible | eligible | PASS |
| B2 | Branch `cse` vs job branch `CSE` | eligible (case-insensitive) | eligible | PASS |
| B3 | Student fails CGPA, backlogs, branch and year | 4 reasons | 4 reasons with values | PASS |
| B4 | Student without CGPA, job with min CGPA | not eligible | not eligible | PASS |
| B5 | Job without criteria | eligible | eligible | PASS |
| B6 | CGPA exactly equal to minimum; backlogs exactly equal to maximum | eligible | eligible | PASS |
| B7 | CSV: quoted field with comma; escaped quotes | parsed correctly | parsed correctly | PASS |
| B8 | Skill tags `" Java"`, `"java"`, `"SQL "` | 2 unique tags | 2 | PASS |
| B9 | Import `scripts/sample-students.csv` | 4 imported, 1 skipped (invalid email) | 4 / 1, error "Row 6: invalid email" | PASS |
| B10 | Re-import the same file | 0 imported, 5 skipped | 0 / 5 | PASS |
| B11 | CSV with cgpa 11, year "twenty", backlogs −1, duplicate email (different case) and duplicate roll inside the file, missing name, blank line | 2 imported, 6 skipped, valid rows kept | 2 / 6 with a message per row | PASS |
| B12 | Wrong CSV header; non-.csv file | rejected (400) | rejected | PASS |
| B13 | Recommendations: expired job excluded, job due today included | as expected | as expected | PASS |
| B14 | Ranking: eligible before ineligible, then by skill match | Frontend 100 % → Java 67 % → Python 0 % → (ineligible) 100 % | exactly that order | PASS |
| B15 | Matched / missing skills and ineligibility reason returned; `limit` respected | present | present | PASS |
| B16 | Anonymous registration with `role: TPO` | 403, no account created | AccessDeniedException, 0 users | PASS |
| B17 | Student self-registration | STUDENT account + linked profile, email lower-cased, password hashed | as expected | PASS |
| B18 | Duplicate registration (different letter case) | 409 | DuplicateResourceException | PASS |
| B19 | Register with an email the TPO already added | linked to that profile, no duplicate | linked | PASS |
| B20 | Register with someone else's `studentId` | rejected | BadRequestException | PASS |
| B21 | Login with upper-case email; wrong password | success; 401 | success; InvalidCredentialsException | PASS |
| B22 | Logged-in TPO creates another TPO | allowed | allowed | PASS |
| B23 | Ineligible student applies | 422 with reason | "minimum CGPA is 7.0 (yours is 6.5)" | PASS |
| B24 | Student applies on behalf of another student | 403 | AccessDeniedException | PASS |
| B25 | Eligible student applies on deadline day (studentId from token) | 201, APPLIED | APPLIED | PASS |
| B26 | Duplicate application | 409 | DuplicateResourceException | PASS |
| B27 | Apply after deadline | 400 | BadRequestException "deadline has passed" | PASS |
| B28 | Student reads / withdraws another student's application | 403 | AccessDeniedException | PASS |
| B29 | Student withdraws after INTERVIEW | 400 | BadRequestException | PASS |
| B30 | Placement with joining date before offer date | 400 | BadRequestException | PASS |
| B31 | Record placement | application becomes OFFERED; second placement 409; application can't be deleted | as expected | PASS |
| B32 | Dashboard after the above | totals 2/1/1, 5 statuses in order, rate 50 %, avg = max = 12 LPA, open jobs 1, by company `Acme=1`, by branch `CSE=1` | exactly that | PASS |

**Result: 53 / 53 scenario checks passed** (25 in harness 1, 28 in harness 2). Raw output is in Appendix A.

What these scenarios do **not** cover: the HTTP layer (URL rules in `SecurityConfig`, JSON
serialization, status-code mapping in `GlobalExceptionHandler`), JPA/Hibernate behaviour against
a real database, and the JWT library. Those are covered by the MockMvc tests in section 4,
which must be run with Maven.

## 4. Automated tests added to the project — run them on your machine

| Suite | File | What it checks | Command | Status here |
|---|---|---|---|---|
| Backend unit | `backend/src/test/java/.../service/EligibilityAndCsvTest.java` | eligibility rules, CSV parser, tag cleaning (7 tests) | `cd backend && mvn test` | NOT RUN (Maven Central blocked) |
| Backend integration (MockMvc + H2, `dev` profile) | `backend/src/test/java/.../integration/SecurityAndWorkflowIntegrationTest.java` | health; TPO self-registration blocked; 401 for anonymous access to students/applications/dashboard; wrong password 401; full workflow: company → job → register → not eligible 422 → TPO edits CGPA → apply 201 → duplicate 409 → student status change 403 → TPO status change → placement → dashboard → own recommendations 200 → other student's profile 403 → student list 403 → notices 403/201; CSV import 2 imported/2 skipped | `cd backend && mvn test` | NOT RUN |
| Frontend unit (Karma) | `app.component.spec.ts`, `header.component.spec.ts` | shell renders; header for visitor / TPO / student | `cd frontend && npm test -- --watch=false --browsers=ChromeHeadless` | NOT RUN (npm registry blocked) |
| Frontend production build | – | `ng build` compiles all templates and types | `cd frontend && npm run build -- --configuration production` | NOT RUN |
| Backend package | – | `mvn clean package` builds the JAR | `cd backend && mvn clean package` | NOT RUN |
| Docker image | `backend/Dockerfile` | image builds and starts | `docker build -t cpp-backend ./backend` | NOT RUN (Docker Hub blocked) |

Please run these and fill in the "Your result" column of section 5. If anything fails, the
error output plus `COMPLETE_SETUP_AND_DEPLOYMENT_GUIDE.md` Part G should point to the fix.

## 5. Functional test checklist (the 20 required areas)

| # | Area | Expected result | Evidence produced here | Status here | Your result |
|---|---|---|---|---|---|
| 1 | Frontend production build | `ng build` succeeds | TS parse (S4), template balance (S5) | NOT RUN (partial static checks pass) | |
| 2 | Backend Maven build | `mvn package` succeeds | S1, S2, S3 | NOT RUN (partial compile passes) | |
| 3 | Backend startup | "Started PortalApplication" | – | NOT RUN | |
| 4 | Database connectivity | `/api/health` → `database: UP` | Integration test `healthIsPublic` written | NOT RUN | |
| 5 | Registration and login | student registers; TPO logs in; bad password 401 | B16–B22 | PASS (service level) | |
| 6 | JWT authentication | token required for protected endpoints; expired → 401, frontend logs out | Code review; integration test `studentDataIsNotPublic` | NOT RUN | |
| 7 | Role-based authorization | students blocked from TPO actions; TPO allowed | B16, B22, B24, B28; integration test | PASS (service level) / HTTP NOT RUN | |
| 8 | Student CRUD | create/read/update/delete; student edits only own phone/skills/resume | Integration test (TPO update); B19 | NOT RUN at HTTP level | |
| 9 | Company CRUD | create/list/update/delete; delete blocked while jobs exist | Integration test (create) | NOT RUN | |
| 10 | Job CRUD | create/list/update/delete with eligibility fields | Integration test (create) | NOT RUN | |
| 11 | Eligibility verification | server rejects ineligible with reasons | B1–B6, B23 | PASS | |
| 12 | Job applications | eligible student can apply; deadline enforced | B25, B27 | PASS | |
| 13 | Duplicate application prevention | 409 + DB unique constraint | B26 (+ existing `@UniqueConstraint`) | PASS (service level) | |
| 14 | Application status updates | TPO only | B29, B31; integration test | PASS (service level) | |
| 15 | Placement management | record/edit/delete; validations | B30, B31 | PASS (service level) | |
| 16 | Dashboard statistics | correct totals and breakdowns | B32 | PASS (service level) | |
| 17 | Notices | public read, TPO publish/delete | Integration test | NOT RUN | |
| 18 | CSV import | valid rows kept, bad rows reported | B9–B12 | PASS (service level) | |
| 19 | Job recommendations | based on real skills/eligibility | B13–B15 | PASS | |
| 20 | Frontend/backend integration | UI calls API with JWT; CORS ok | Code review only | NOT RUN | |

## 6. Bugs found and fixed during this work

| # | Severity | Bug in the source project | Fix |
|---|---|---|---|
| 1 | Critical | `POST /api/auth/register` trusted `role` from the request — anyone could create a TPO (admin) account from the public Register page | Public registration is STUDENT-only; TPO bootstrap via env vars; only TPOs create TPOs |
| 2 | Critical | Register page listed **all students' names and emails** to anonymous visitors and let anyone link their account to any profile | Dropdown removed; linking only by matching email |
| 3 | High | `GET /api/**` was public: student profiles, applications, placements and dashboard were readable without login | Per-endpoint rules; ownership checks |
| 4 | High | A student could apply for, view or withdraw **another** student's applications by changing `studentId` | Server-side ownership checks via `CurrentUser` |
| 5 | High | Weak default JWT secret (`change-this-secret-in-env`, padded) used silently if `JWT_SECRET` was missing | App refuses to start without a ≥32-char secret (dev profile has its own) |
| 6 | Medium | CORS allowed every `*.vercel.app` and `*.up.railway.app` site | Only localhost + configured origins |
| 7 | Medium | Application deadline was stored but never enforced | Enforced on apply; closed jobs shown as "Closed" |
| 8 | Medium | CSV import: blank roll numbers saved as `""` → second such row violated the unique constraint; one DB error could roll back the whole import; no quote support; bad numbers gave raw Java messages | Row-level validation, NULL for blanks, per-row transactions, quoted CSV, clear messages |
| 9 | Medium | Unauthenticated / forbidden requests returned empty 403 bodies; unexpected errors had no handler | JSON 401/403 and catch-all 500 handler (logged server-side) |
| 10 | Low | Branch eligibility was case-sensitive (`cse` ≠ `CSE`) | Case-insensitive |
| 11 | Low | Recommendation score (Jaccard) went *down* when a student listed more skills | Score = share of the job's required skills the student has |
| 12 | Low | Student self-registration with an email the TPO already added created a duplicate profile / failed | Links to the existing profile |
| 13 | Low | Frontend: expired tokens kept the user "logged in" with failing pages; unknown URLs showed a blank page | Expiry check + 401 interceptor; `**` redirect |

## 7. Remaining limitations

1. **Builds and the HTTP-level tests were not executed here** (section 1). Run section 4 before submitting or deploying.
2. **Not deployed:** no Render URL exists yet; deployment needs your Render login (guide, Part D).
3. **Not pushed:** pushing to `Sarvesh1502/Java_full_stack` needs your GitHub authentication (guide, Part C).
4. API responses still return JPA entities (with Jackson's Hibernate module) rather than dedicated response DTOs; requests do use validated DTOs. Sensitive data (passwords) is never part of these entities' responses — the `User` entity is never returned.
5. Free Render PostgreSQL expires after 30 days; free web service sleeps after 15 idle minutes.
6. Passwords: minimum 6 characters for students (8 for the bootstrap TPO); no password-reset or e-mail verification flow.
7. Notifications are in-app notices only (no e-mail/SMS).

## Appendix A — Raw output of the executed scenario harnesses

```text
PASS eligible when all criteria met
PASS branch match is case-insensitive
PASS 4 reasons for 4 failed criteria -> [minimum CGPA is 7.5 (yours is 6.9), maximum backlogs allowed is 0 (you have 2), open only to branches ECE, open only to the 2026 graduating batch]
PASS missing CGPA fails a min-CGPA job
PASS no criteria = eligible
PASS boundary: cgpa equal to min is eligible
PASS boundary: backlogs equal to max is eligible
PASS csv quoted comma
PASS csv escaped quotes
PASS cleanTags dedupes case-insensitively
PASS sample CSV: 4 imported, 1 skipped -> 4/1 [Row 6: invalid email (not-an-email)]
PASS quoted name stored correctly: Rao, Kiran
PASS skills split on | : [JavaScript, Node.js, React]
PASS blank phone stored as null
PASS re-import: all duplicates skipped, nothing imported -> 0/5
PASS tricky CSV: 2 imported, 6 skipped -> 2/6 [Row 2: cgpa must be between 0 and 10, Row 3: graduationYear must be a whole number (got 'twenty'), Row 4: backlogs cannot be negative, Row 6: email repeated in this file (D1@X.EDU), Row 7: roll number repeated in this file (X4), Row 8: name and email are required]
PASS wrong header rejected with 400
PASS non-.csv file rejected
     ranking: [Frontend (eligible, 1/1)=100%, Java Dev (eligible, 2/3)=67%, Python (eligible, 0/1)=0%, High CGPA (not eligible, 3/3)=100%(x)]
PASS expired job excluded
PASS job due today still included
PASS eligible ranked before ineligible
PASS highest match first among eligible
PASS matched/missing skills reported: [Java, SQL] / [Docker]
PASS ineligibility reason given: [minimum CGPA is 9.0 (yours is 7.5)]
PASS limit respected

RESULT: 25 passed, 0 failed
```

```text
PASS anonymous cannot register as TPO -> AccessDeniedException: Only an existing TPO can create another TPO account
PASS no user was created by the failed TPO registration
PASS student self-registers, profile created & linked (studentId=1)
PASS email normalised to lower case: asha@x.edu
PASS password stored hashed
PASS duplicate email (other case) rejected -> DuplicateResourceException: An account with this email already exists: asha@x.edu
PASS auto-links to existing profile with same email
PASS cannot link to someone else's profile id -> BadRequestException: You can only link to a student profile that was created with your own email address
PASS login is case-insensitive on email
PASS wrong password -> InvalidCredentialsException: Invalid email or password
PASS an existing TPO can create another TPO
PASS ineligible student gets 422 with reason -> NotEligibleException: Not eligible for this job: minimum CGPA is 7.0 (yours is 6.5)
PASS student cannot apply on behalf of another -> AccessDeniedException: You can only access your own student records
PASS eligible student applies (studentId taken from token), deadline today allowed
PASS duplicate application -> DuplicateResourceException: Student has already applied to this job
PASS deadline passed -> BadRequestException: The application deadline for this job has passed
PASS student cannot read another's application -> AccessDeniedException: You can only access your own student records
PASS student cannot withdraw another's application
PASS student cannot withdraw after INTERVIEW -> BadRequestException: This application can no longer be withdrawn (status: INTERVIEW)
PASS joining before offer rejected -> BadRequestException: Joining date cannot be before the offer date
PASS placement sets application to OFFERED
PASS second placement for same application -> 409
PASS TPO cannot delete an application that has a placement
     dashboard: students=2 apps=1 placements=1 placed=1 rate=50.0% avg=12.0 max=12.0 open=1 byStatus={APPLIED=0, SHORTLISTED=0, INTERVIEW=0, OFFERED=1, REJECTED=0} byCompany={Acme=1} byBranch={CSE=1}
PASS dashboard totals
PASS status map has all 5 statuses in order
PASS placement rate 50% and packages
PASS open jobs excludes expired
PASS by company / branch

RESULT: 28 passed, 0 failed
```
