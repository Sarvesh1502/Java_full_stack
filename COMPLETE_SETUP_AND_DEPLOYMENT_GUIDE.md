# Complete Setup and Deployment Guide

Campus Placement Portal — from a fresh computer to a live website on Render's free plan.

- **Your repository:** https://github.com/Sarvesh1502/Java_full_stack
- Commands are given for **Windows PowerShell** first, with macOS/Linux equivalents where they differ.
- Text in `<angle brackets>` is a placeholder: replace it, including the brackets.

---

## Contents

- [Part A — Prerequisites](#part-a--prerequisites)
- [Part B — Download and run locally](#part-b--download-and-run-locally)
- [Part C — Push updates to GitHub](#part-c--push-updates-to-github)
- [Part D — Deploy the backend on Render](#part-d--deploy-the-backend-on-render)
- [Part E — Frontend integration and deployment](#part-e--frontend-integration-and-deployment)
- [Part F — Testing the deployed application](#part-f--testing-the-deployed-application)
- [Part G — Troubleshooting](#part-g--troubleshooting)
- [Appendix — Environment variables](#appendix--environment-variables)

---

## Part A — Prerequisites

Install these once. After each install, **close and reopen PowerShell** so the new
commands are found.

### A1. Java 17 (JDK)

1. Download **Eclipse Temurin 17 (LTS)** for Windows x64, `.msi` installer, from https://adoptium.net/temurin/releases/?version=17
2. In the installer, enable **"Set JAVA_HOME variable"** and **"Add to PATH"**.
3. Verify:

```powershell
java -version      # should print: openjdk version "17.x.x"
echo $env:JAVA_HOME
```

> If `java -version` shows another version (e.g. 8 or 21), see [G2](#g2-java-version-mismatch).

### A2. Maven 3.9+

1. Download the **Binary zip archive** from https://maven.apache.org/download.cgi
2. Extract it, e.g. to `C:\tools\apache-maven-3.9.x`.
3. Add `C:\tools\apache-maven-3.9.x\bin` to PATH: Start → "Edit the system environment variables" → *Environment Variables…* → under *User variables* select **Path** → *Edit* → *New* → paste the path → OK.
4. Verify (new PowerShell window):

```powershell
mvn -v             # shows Maven 3.9.x and "Java version: 17..."
```

(Alternatively `winget install Apache.Maven` or `choco install maven` if you use those tools.
macOS: `brew install maven`; Ubuntu: `sudo apt install maven`.)

### A3. Node.js and npm

1. Install **Node.js 22 LTS** from https://nodejs.org (the `.msi` also installs npm).
2. Verify:

```powershell
node -v            # v22.x (20.19 or newer also works)
npm -v
```

If PowerShell says *"running scripts is disabled on this system"* when you run `npm` or `ng`:

```powershell
Set-ExecutionPolicy -Scope CurrentUser -ExecutionPolicy RemoteSigned
```

### A4. Angular CLI (optional)

The project already contains the Angular CLI as a dev dependency, so `npm start`,
`npm run build` and `npx ng ...` work without a global install. If you want the global
`ng` command:

```powershell
npm install -g @angular/cli@19
ng version
```

### A5. Git

1. Install from https://git-scm.com/download/win (defaults are fine).
2. Tell Git who you are (use your GitHub email):

```powershell
git --version
git config --global user.name  "<Your Name>"
git config --global user.email "<you@example.com>"
```

### A6. GitHub account

You already have one (**Sarvesh1502**). When Git asks you to sign in for the first push,
a browser window from *Git Credential Manager* opens — sign in and approve. If you are
asked for a password in the terminal instead, use a **Personal Access Token**:
GitHub → Settings → Developer settings → Personal access tokens → *Fine-grained tokens* →
Generate → repository access: *Java_full_stack* → permissions: *Contents: Read and write*.
Paste the token when Git asks for the password. Never commit or share the token.

### A7. Render account

1. Go to https://render.com → **Get Started** → **Sign up with GitHub** (simplest, it also connects your repositories).
2. No credit card is needed for the free services used in this guide.

### A8. Editor

VS Code (https://code.visualstudio.com) with the extensions *Extension Pack for Java*,
*Spring Boot Extension Pack* and *Angular Language Service* — or IntelliJ IDEA Community.

---

## Part B — Download and run locally

### B1. Clone your repository

```powershell
cd $HOME\Documents
git clone https://github.com/Sarvesh1502/Java_full_stack.git
cd Java_full_stack
dir            # you should see backend, frontend, scripts, render.yaml, README.md ...
```

### B2. Open the project

- **VS Code:** `code .` (or File → Open Folder → `Java_full_stack`).
- **IntelliJ:** File → Open → select `Java_full_stack/backend/pom.xml` → *Open as Project*.
  Set the Project SDK to 17 (File → Project Structure → SDK).

### B3. Configure the backend database

Two options:

| Option | When to use | What to do |
|---|---|---|
| **H2 (in-memory)** — recommended for first run | No database install needed. Data is wiped when the backend stops. | Run with the `dev` profile (next step). Nothing to configure. |
| **Local PostgreSQL** | You want data to survive restarts, or to test exactly like production. | Install PostgreSQL 15+, create a DB, set env vars (below). |

Local PostgreSQL setup (optional):

```powershell
# after installing PostgreSQL from https://www.postgresql.org/download/windows/
psql -U postgres -c "CREATE DATABASE placement_portal;"

# in the PowerShell window where you will start the backend:
$env:DB_HOST="localhost"; $env:DB_PORT="5432"; $env:DB_NAME="placement_portal"
$env:DATABASE_USERNAME="postgres"; $env:DATABASE_PASSWORD="<your postgres password>"
$env:JWT_SECRET="local-dev-secret-at-least-32-characters-long"
$env:TPO_ADMIN_EMAIL="tpo@demo.edu"; $env:TPO_ADMIN_PASSWORD="password123"
```

Tables are created automatically on first start (`ddl-auto=update`, which only adds
tables/columns and never deletes data).

### B4. Start the Spring Boot backend

```powershell
cd backend
# H2 / dev profile (PowerShell needs the quotes around -D...):
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"

# OR, local PostgreSQL (after setting the env vars in B3):
mvn spring-boot:run
```

macOS/Linux: `mvn spring-boot:run -Dspring-boot.run.profiles=dev`

The first run downloads dependencies (a few minutes). Wait for
`Started PortalApplication in ... seconds`. Leave this window open.

Check it in a browser or a second PowerShell window:

```powershell
Invoke-RestMethod http://localhost:8080/api/health
# status: UP, database: UP
```

With the `dev` profile you also get:
- the demo placement-officer login **tpo@demo.edu / password123**
- the H2 console at http://localhost:8080/h2-console (JDBC URL `jdbc:h2:mem:placement_portal`, user `sa`, empty password)

### B5. Start the Angular frontend

Open a **second** PowerShell window:

```powershell
cd $HOME\Documents\Java_full_stack\frontend
npm ci          # first time only; installs exact versions from package-lock.json
npm start       # same as: npx ng serve
```

Open http://localhost:4200. The frontend calls `http://localhost:8080/api`
(set in `frontend/src/environments/environment.ts`).

### B6. (Optional) Load demo data

Requires Python 3 (https://www.python.org/downloads/ — tick "Add python.exe to PATH").
With the backend running:

```powershell
cd $HOME\Documents\Java_full_stack
python scripts\seed.py http://localhost:8080
```

It logs in as `tpo@demo.edu` and creates companies, students (with logins, password
`studentpass`), jobs, applications, placements and notices.

### B7. Verify the application works

1. **Home page** shows "API status: Connected".
2. **Log in** as `tpo@demo.edu` / `password123` → you land on the **Dashboard**.
3. **Companies → Add**, then **Jobs → Post a job** for that company (set min CGPA, skills, deadline).
4. **Students → Import CSV** → choose `scripts/sample-students.csv` → 4 imported, 1 skipped (invalid email row — on purpose).
5. **Log out**, **Register** as a student using `aarav.sharma@demo.edu` (an imported email) → the account is linked to that profile automatically.
6. **Jobs → Apply**; try applying twice (blocked); **For You** shows recommendations; **My Profile** lets you edit skills.
7. Log back in as TPO → **Applications** → change status → **Record placement** → see the Dashboard update.

### B8. Run the automated tests

```powershell
cd backend
mvn test                                   # unit + integration tests on H2

cd ..\frontend
npm test -- --watch=false --browsers=ChromeHeadless   # needs Google Chrome installed
npm run build -- --configuration production           # production build check
```

---

## Part C — Push updates to GitHub

### C1. First push of this project to your empty repository

You received the project in one of two forms:

**(a) `Campus_Placement_Portal_History.bundle` (keeps the full Git history — preferred):**

```powershell
cd $HOME\Documents
git clone Campus_Placement_Portal_History.bundle Java_full_stack
cd Java_full_stack
git remote set-url origin https://github.com/Sarvesh1502/Java_full_stack.git
git branch -M main
git push -u origin main
```

**(b) `Campus_Placement_Portal_Complete.zip` (source only, no history):**

```powershell
# extract the ZIP, then:
cd <path to the extracted folder>
git init
git branch -M main
git add .
git commit -m "Campus Placement Portal: complete project"
git remote add origin https://github.com/Sarvesh1502/Java_full_stack.git
git push -u origin main
```

If the push is rejected with *"Updates were rejected because the remote contains work that
you do not have locally"*, your GitHub repository is not empty (e.g. you created it with a
README). **Do not force-push.** Push to a separate branch instead and merge on GitHub:

```powershell
git push -u origin main:campus-placement-portal
```

Then on GitHub open *Pull requests → New pull request*, base `main` ← compare
`campus-placement-portal`, review, and merge. If GitHub reports conflicts (usually only a
README), use *Resolve conflicts*, keep this project's version, and merge.

### C2. Verify on GitHub

1. Open https://github.com/Sarvesh1502/Java_full_stack — you should see `backend/`, `frontend/`, `render.yaml`, `README.md` and the other guides.
2. Compare the latest commit hash:

```powershell
git log -1 --format="%H %s"
git ls-remote origin main        # the hash must be the same
```

### C3. Everyday workflow for future changes

```powershell
git status                       # what changed?
git diff                         # see the exact changes
git add .                        # stage everything (or: git add <file>)
git commit -m "Describe what you changed"
git push                         # upload to GitHub (main)
```

Tips:
- Pull before you start working on another computer: `git pull`.
- Never commit secrets. `.gitignore` already excludes `.env`, `*.env`, `node_modules/`, `target/`, `dist/`.
- Each push to `main` triggers an automatic redeploy on Render (Part D) if auto-deploy is on.

---

## Part D — Deploy the backend on Render

You can deploy with the **Blueprint** (one click creates the database, backend and
frontend from `render.yaml`) — recommended — or create each service manually (D8).

### Free-tier facts — read before deploying

| Fact | What it means for you |
|---|---|
| Free web services **spin down after 15 minutes** without traffic. | The first request afterwards takes about a minute (cold start). Open `/api/health` a minute before a demo. |
| Free web services have an **ephemeral filesystem**. | Nothing is stored on disk; all data is in PostgreSQL. (This project does not write files.) |
| A **free Render PostgreSQL database expires 30 days after creation**; you then have 14 days to upgrade before it is deleted. Only one free database per account. | Fine for a course demo. Before day 30 either export your data (D10) and create a new free DB, or use a permanently free external Postgres such as **Neon** (D9). |
| 750 free instance hours per workspace per month. | Enough for one always-on service; a sleeping service uses no hours. |
| Free static sites are free and do not sleep. | The Angular frontend loads instantly; only API calls wait for a cold backend. |

No step below needs a credit card or a paid plan. Always choose **Free** when asked.

### D1. Connect GitHub to Render

1. Log in at https://dashboard.render.com.
2. Account menu → **Account Settings → Git Providers** (or you will be prompted on first use) → **Connect GitHub**.
3. In GitHub's screen choose *Only select repositories* → **Java_full_stack** → *Install / Save*.

### D2. Create everything from the Blueprint

1. Render Dashboard → **New +** → **Blueprint**.
2. Select repository **Sarvesh1502/Java_full_stack**, branch **main**. Render reads `render.yaml`.
3. Give the Blueprint a name (e.g. `campus-placement`).
4. Render shows the resources it will create — all on free plans:
   - `placement-db` (PostgreSQL, Free)
   - `campus-placement-backend` (Web Service, Docker, Free)
   - `campus-placement-frontend` (Static Site)
5. Render asks for the values marked `sync: false`:

| Key | Service | What to enter now |
|---|---|---|
| `TPO_ADMIN_EMAIL` | backend | The placement officer's login email, e.g. `tpo@yourcollege.edu` |
| `TPO_ADMIN_PASSWORD` | backend | A strong password, **8+ characters** (store it in a password manager) |
| `CORS_ALLOWED_ORIGINS` | backend | `https://campus-placement-frontend.onrender.com` (adjust in D6 if Render gives a different URL) |
| `API_BASE_URL` | frontend | `https://campus-placement-backend.onrender.com/api` (adjust in D6 if different) |

6. Click **Apply**. Render creates the DB first, then builds the backend Docker image
   (5–10 minutes the first time) and the frontend.

`JWT_SECRET` is generated automatically (`generateValue: true`), and the database
variables are filled from `placement-db` automatically — you do not type them.

### D3. What the Blueprint configures (for reference / manual setup)

**Backend web service**
- Runtime: **Docker**; Dockerfile path `./backend/Dockerfile`; Docker build context `./backend` (this is the "root directory" for the backend).
- Instance type: **Free**.
- Health check path: `/api/health` (returns 200 only when the DB connection works).
- Port: Render injects `PORT`; Spring Boot reads it (`server.port=${PORT:8080}`) and binds to `0.0.0.0`.
- The Dockerfile builds with Maven, runs as a non-root user, and limits the JVM to 75 % of the 512 MB RAM.

**Database**: PostgreSQL, plan Free, database `placement_portal`, user `placement_app`.
The backend connects over Render's internal network using `DB_HOST`/`DB_PORT`/`DB_NAME`/`DATABASE_USERNAME`/`DATABASE_PASSWORD`.

### D4. Watch the build and check logs

Dashboard → `campus-placement-backend` → **Logs**. A good start ends with lines like:

```text
TPO bootstrap: created placement-officer account tpo@yourcollege.edu
Tomcat started on port 10000 (http)
Started PortalApplication in 25.3 seconds
==> Your service is live 🎉
```

Problems? Jump to [Part G](#part-g--troubleshooting) — the log message usually names the cause.

### D5. Get the backend URL

On the backend service page, the URL is shown under the name, e.g.
`https://campus-placement-backend.onrender.com`. Your **API base URL** is that plus `/api`.

Test it:

```powershell
Invoke-RestMethod https://<your-backend>.onrender.com/api/health
```

Expected: `status UP`, `database UP`. (If it times out once, it was asleep — retry after a minute.)

### D6. If Render added a suffix to your URLs

Service names are global; if `campus-placement-backend` was taken, Render uses something
like `campus-placement-backend-ab12.onrender.com`. Then:

1. Backend → **Environment** → edit `CORS_ALLOWED_ORIGINS` = your exact **frontend** URL (no trailing slash; several URLs separated by commas) → **Save Changes** (redeploys).
2. Frontend → **Environment** → edit `API_BASE_URL` = `https://<your-backend>.onrender.com/api` → Save → **Manual Deploy → Clear build cache & deploy** (the URL is baked in at build time).

### D7. Redeploys and data safety

- Every push to `main` redeploys automatically. Manual: service → **Manual Deploy → Deploy latest commit**.
- Redeploying does **not** delete database records: the schema mode is `update` (adds new tables/columns only). Never set `JPA_DDL_AUTO` to `create` or `create-drop` in production.
- Rotating `JWT_SECRET` logs everybody out (old tokens become invalid) but loses no data.
- Changing `TPO_ADMIN_PASSWORD` later does **not** change an existing account's password (the bootstrap never overwrites accounts).

### D8. Manual setup (without the Blueprint)

1. **New + → PostgreSQL** → Name `placement-db`, Database `placement_portal`, User `placement_app`, Region (pick one near you), Plan **Free** → Create. Open it and keep the *Connections* panel handy.
2. **New + → Web Service** → *Build and deploy from a Git repository* → `Java_full_stack` →
   - Name `campus-placement-backend`, Branch `main`, Region **same as the database**
   - Language/Runtime **Docker**, Root Directory `backend` (Dockerfile path `./Dockerfile`)
   - Instance Type **Free**
   - Advanced → Health Check Path `/api/health`
   - Environment variables: copy from the DB's *Connections* panel — `DB_HOST` = *Hostname* (internal), `DB_PORT` = `5432`, `DB_NAME` = `placement_portal`, `DATABASE_USERNAME` = *Username*, `DATABASE_PASSWORD` = *Password*; plus `JWT_SECRET` (click *Generate*), `TPO_ADMIN_EMAIL`, `TPO_ADMIN_PASSWORD`, `CORS_ALLOWED_ORIGINS`.
   - Create Web Service.
3. Frontend: see Part E3.

### D9. Permanent free alternative: Neon PostgreSQL

Neon's Free plan is permanent (no 30-day expiry; 1 GB storage per project; the database
scales to zero when idle). To use it instead of Render's database:

1. Sign up at https://neon.com → create a project (pick a region close to your Render region).
2. Dashboard → **Connect** → copy the connection details: host (e.g. `ep-xxx.ap-southeast-1.aws.neon.tech`), database (`neondb`), user, password.
3. Render backend → **Environment** — replace the database variables (remove the `fromDatabase` links if you used the Blueprint):

| Key | Value |
|---|---|
| `DB_HOST` | `<ep-xxx...neon.tech>` |
| `DB_PORT` | `5432` |
| `DB_NAME` | `neondb` |
| `DATABASE_USERNAME` | `<neon user>` |
| `DATABASE_PASSWORD` | `<neon password>` |
| `DB_PARAMS` | `?sslmode=require` |

4. Save → redeploy → check `/api/health`. Tables are created automatically.

### D10. Backing up / moving data before the free Render DB expires

From the database page → *Connections* → copy the **External Database URL**, then on a
machine with PostgreSQL client tools:

```powershell
pg_dump "<external database url>" -Fc -f placement_backup.dump
# restore into the new database (Render or Neon):
pg_restore --no-owner -d "<new external database url>" placement_backup.dump
```

---

## Part E — Frontend integration and deployment

### E1. How the frontend finds the backend

- Local: `frontend/src/environments/environment.ts` → `http://localhost:8080/api`.
- Production: `frontend/src/environments/environment.prod.ts`. On Render it is **regenerated at
  build time** from the `API_BASE_URL` variable by `frontend/scripts/set-api-url.js`, so you never
  have to edit code when the backend URL changes.

### E2. CORS

The backend only accepts browser calls from `http://localhost:4200` and the origins listed in
`CORS_ALLOWED_ORIGINS`. Set it to your exact frontend URL, scheme included, no trailing slash:

```text
CORS_ALLOWED_ORIGINS=https://campus-placement-frontend.onrender.com
```

### E3. Deploy the frontend as a Render Static Site (free)

Already done if you used the Blueprint. Manually:

1. **New + → Static Site** → repository `Java_full_stack`, branch `main`.
2. Root Directory: *(leave empty)*
3. Build Command:
   `cd frontend && npm ci && node scripts/set-api-url.js && npx ng build --configuration production`
4. Publish Directory: `frontend/dist/frontend/browser`
5. Environment: `API_BASE_URL` = `https://<your-backend>.onrender.com/api`, `NODE_VERSION` = `22`
6. Create Static Site → when live, open **Redirects/Rewrites** → add rule: Source `/*`, Destination `/index.html`, Action **Rewrite** (so refreshing `/jobs` works).
7. Copy the site URL into the backend's `CORS_ALLOWED_ORIGINS` (D6).

### E4. Build the frontend yourself (any static host)

```powershell
cd frontend
$env:API_BASE_URL="https://<your-backend>.onrender.com/api"
npm ci
npm run build:prod
# output: frontend\dist\frontend\browser  -> upload to any static host with an SPA rewrite to index.html
```

A `frontend/Dockerfile` (nginx) is also included if you prefer a container:
`docker build --build-arg API_BASE_URL=https://<backend>/api -t cpp-frontend ./frontend`.

---

## Part F — Testing the deployed application

Wake the backend first (open `/api/health` and wait for `UP`). Replace the URLs below.

| # | Check | How | Expected |
|---|---|---|---|
| 1 | Backend health | Open `https://<backend>/api/health` | `{"status":"UP","database":"UP",...}` |
| 2 | API connectivity | Open `https://<backend>/api/jobs` | `[]` or a JSON list |
| 3 | Security | Open `https://<backend>/api/students` | `401` JSON: "Authentication required" |
| 4 | Frontend ↔ backend | Open the frontend home page | "API status: Connected" |
| 5 | TPO login | Log in with `TPO_ADMIN_EMAIL` / `TPO_ADMIN_PASSWORD` | Redirect to Dashboard |
| 6 | Dashboard | Dashboard page | Counters and charts load (zeros on a new DB) |
| 7 | Company & job | Add a company, post a job | Appear in lists |
| 8 | Student CRUD | Students → Add / Edit / Delete; Import CSV | Changes persist after refresh |
| 9 | Registration | Log out → Register a student | Logged in, lands on Jobs |
| 10 | Job application | Apply to a job; apply again | First succeeds; second shows "already applied" |
| 11 | Eligibility | Apply to a job with min CGPA above the student's | Message explains which criterion failed |
| 12 | TPO workflow | Applications → change status → Record placement | Status updates; Dashboard placement counts rise |
| 13 | Notices | TPO publishes a notice; student sees it on Home/Notices | Visible |

Quick API smoke test from PowerShell:

```powershell
$api = "https://<backend>.onrender.com/api"
Invoke-RestMethod "$api/health"
$body = @{ email = "<tpo email>"; password = "<tpo password>" } | ConvertTo-Json
$login = Invoke-RestMethod -Method Post -Uri "$api/auth/login" -ContentType "application/json" -Body $body
$h = @{ Authorization = "Bearer $($login.token)" }
Invoke-RestMethod "$api/dashboard/stats" -Headers $h
```

Optional demo data on the live site (only on a demo database!):

```powershell
python scripts\seed.py https://<backend>.onrender.com <tpo email> <tpo password>
```

---

## Part G — Troubleshooting

### G1. Maven build failures
- **`mvn` is not recognized** → Maven's `bin` folder is not on PATH (A2); reopen PowerShell.
- **`Could not resolve dependencies` / timeouts** → check internet/proxy; retry `mvn -U clean package`. Corporate/college networks may block Maven Central — try another network or hotspot.
- **`Unknown lifecycle phase ".run.profiles=dev"`** (PowerShell) → put quotes around it: `mvn spring-boot:run "-Dspring-boot.run.profiles=dev"`.
- **Tests fail during packaging** → see the report in `backend/target/surefire-reports`; to build without tests: `mvn clean package -DskipTests`.

### G2. Java version mismatch
- `release version 17 not supported` or `class file has wrong version` → Maven is using an older JDK. Run `mvn -v` and check "Java version". Set JAVA_HOME:
  ```powershell
  setx JAVA_HOME "C:\Program Files\Eclipse Adoptium\jdk-17.<x>-hotspot"
  ```
  then open a new PowerShell. In IntelliJ set Project SDK = 17 and Maven → Runner → JRE = 17.

### G3. Angular build errors
- **`npm ci` fails with ERESOLVE / lockfile errors** → make sure Node is 20.19+ (`node -v`); delete `node_modules` and run `npm ci` again.
- **`ng` not recognized** → use `npx ng ...` or `npm start`.
- **Budget exceeded** warnings → warnings do not fail the build; errors do. Read the first error line.
- **Port 4200 in use** → `npx ng serve --port 4300` (then also add `http://localhost:4300` to `CORS_ALLOWED_ORIGINS` for the backend).

### G4. CORS errors
Browser console: *"blocked by CORS policy: No 'Access-Control-Allow-Origin' header"*.
- `CORS_ALLOWED_ORIGINS` must equal the frontend origin **exactly**: `https://`, no path, no trailing slash. Save → wait for redeploy.
- A cold (sleeping) backend can also look like a CORS error, because Render's waiting page has no CORS headers. Open `/api/health` first, then retry.

### G4b. Login stuck on "Logging in..." / request stays *Pending*
This happened on the first deployment (Dec 2026). Two independent causes:
1. **Wrong `API_BASE_URL` on the static site.** The build had baked in
   `https://campus-placement-backend.onrender.com/api?utm_source=chatgpt.com/api` — a different host
   (missing the `-xxxx` suffix Render added) plus a `?utm_source=...` tag pasted from a chat link.
   Requests to that host never answered. Check what a build actually contains: open the site, press F12 →
   *Sources* → `main-*.js` → search `onrender`. It must show exactly `https://<your-backend>.onrender.com/api`.
   The build now **fails** with a clear message if `API_BASE_URL` contains `?`/`#`, a wrong path, or is missing.
2. **`CORS_ALLOWED_ORIGINS` did not match the frontend origin.** DevTools → Network shows
   `CORS error` / `MissingAllowOriginHeader`. Entries are now normalised to `scheme://host` and the backend logs
   `CORS allowed origins: [...]` at startup — check that line in the Render logs.

Remember: changing a **static site** environment variable only takes effect after
**Manual Deploy → Clear build cache & deploy**. Changing a **backend** variable redeploys the backend.

### G5. Database connection failures
Logs show `Connection refused`, `UnknownHostException`, `password authentication failed`, or the health check reports `database: DOWN`.
- Check `DB_HOST`, `DB_PORT`, `DB_NAME`, `DATABASE_USERNAME`, `DATABASE_PASSWORD` (no spaces, no quotes).
- Render DB: backend and database must be in the **same region** to use the internal hostname.
- Expired free Render DB (after 30 days) → create a new one or switch to Neon (D9).
- External DB such as Neon → `DB_PARAMS=?sslmode=require`.
- Locally: is PostgreSQL running? Did you start without the `dev` profile by mistake? Use the `dev` profile for H2.

### G6. Render deployment failures
- **Build fails in Docker** → open the *Events/Logs* of the failed deploy; Maven errors appear there. Make sure the backend builds locally with `mvn clean package`.
- **"No open ports detected" / health check timeout** → the app crashed at startup; scroll up in the logs for the first `ERROR` or `Caused by:`.
- **Out of memory (exit 137)** → the free instance has 512 MB; the Dockerfile already limits the JVM. Keep `DB_POOL_SIZE` at 5 or lower.
- **Blueprint sync error** → `render.yaml` must stay in the repository root; check YAML indentation.

### G7. Incorrect environment variables
- `JWT_SECRET is not set` / `must be at least 32 characters` → add/generate `JWT_SECRET` on the backend.
- `No TPO account exists and TPO_ADMIN_EMAIL / TPO_ADMIN_PASSWORD are not set` → add both, redeploy.
- `TPO bootstrap skipped: TPO_ADMIN_PASSWORD must be at least 8 characters` → use a longer password.
- Frontend calls the wrong backend → fix `API_BASE_URL` on the static site and **Clear build cache & deploy**.

### G8. JWT authentication errors
- **401 "Authentication required"** on protected pages → log in again; tokens last 24 h (`JWT_EXPIRATION_MS`). The frontend logs you out automatically when the token expires.
- **Everyone got logged out after a deploy** → `JWT_SECRET` changed; expected. Log in again.
- **403 "You do not have permission"** → the action needs the TPO role, or a student tried to access another student's data.
- **Cannot register as TPO** → by design. Use `TPO_ADMIN_EMAIL`/`TPO_ADMIN_PASSWORD`, or an existing TPO can call `POST /api/auth/register` with `"role":"TPO"` (see `API_DOCUMENTATION.md`).

### G9. Backend sleeping on the free plan
- First request after 15 idle minutes takes ~1 minute; the home page shows *Connecting…* meanwhile. This is normal on the free plan.
- Before a demo or viva: open `https://<backend>/api/health`, wait for `UP`, then use the site.
- Do not run "keep-alive" pingers; Render discourages them for free services. A paid instance removes spin-down.

---

## Appendix — Environment variables

### Backend (`campus-placement-backend`)

| Variable | Required | Example / default | Purpose |
|---|---|---|---|
| `DB_HOST` | yes (prod) | from Render DB | PostgreSQL host |
| `DB_PORT` | yes (prod) | `5432` | PostgreSQL port |
| `DB_NAME` | yes (prod) | `placement_portal` | Database name |
| `DATABASE_USERNAME` | yes (prod) | from Render DB | DB user (local alias: `DB_USERNAME`) |
| `DATABASE_PASSWORD` | yes (prod) | from Render DB | DB password (local alias: `DB_PASSWORD`) |
| `DB_PARAMS` | no | `?sslmode=require` | Extra JDBC URL parameters (external providers) |
| `DB_POOL_SIZE` | no | `5` | Max DB connections |
| `JWT_SECRET` | **yes** | generated, 32+ chars | Signs login tokens. App will not start without it (except `dev` profile). |
| `JWT_EXPIRATION_MS` | no | `86400000` (24 h) | Token lifetime |
| `CORS_ALLOWED_ORIGINS` | yes (prod) | `https://campus-placement-frontend.onrender.com` | Comma-separated frontend origins |
| `TPO_ADMIN_EMAIL` | yes (first deploy) | `tpo@yourcollege.edu` | First placement-officer account |
| `TPO_ADMIN_PASSWORD` | yes (first deploy) | 8+ chars | Its password (never logged) |
| `JPA_DDL_AUTO` | no | `update` | Schema mode; keep `update` |
| `PORT` | set by Render | `10000` | HTTP port |
| `SPRING_PROFILES_ACTIVE` | no | *(unset)* | Do **not** set to `dev` in production |

Generate a secret yourself (if not using Render's generator):

```powershell
$b = New-Object byte[] 48
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b)
[Convert]::ToBase64String($b)
```

macOS/Linux: `openssl rand -base64 48`

### Frontend (`campus-placement-frontend`)

| Variable | Required | Example | Purpose |
|---|---|---|---|
| `API_BASE_URL` | yes | `https://campus-placement-backend.onrender.com/api` | Backend URL baked into the build |
| `NODE_VERSION` | no | `22` | Node version for the Render build |
