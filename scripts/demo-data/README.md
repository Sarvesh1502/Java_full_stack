# Demo data for the Campus Placement Portal

Adds clearly-marked, interconnected sample data to the PostgreSQL database for demos and testing.
Repository: https://github.com/Sarvesh1502/Java_full_stack

| File | What it does | Changes data? |
|---|---|---|
| `01_inspect_schema.sql` | Lists the real tables, columns, constraints and row counts | No (read-only) |
| `02_seed_demo_data.sql` | Inserts the demo data in one transaction | Inserts only |
| `03_validate_demo_data.sql` | 14 PASS/FAIL checks + statistics | No (read-only) |

## What gets inserted

| Table | Rows | Notes |
|---|---|---|
| `companies` | 5 | Fictional, names end with ` (Demo)`, `.example` websites/emails |
| `students` | 10 | Fictional Indian names, CSE ×3, ISE ×2, ECE ×2, EEE ×2, MECH ×1, batch 2027, emails `@demo.placement.example`, roll numbers `DEMO-…` |
| `student_skills` | 35 | 3–4 skills per student |
| `jobs` | 5 | 12 / 10 / 8 / 6 / 4 LPA; description starts with `[DEMO]`; 2 drives completed, 3 open |
| `job_eligible_branches` | 14 | Allowed branches per job |
| `job_required_skills` | 15 | 3 per job |
| `applications` | 16 | Every application satisfies the job's eligibility rules; APPLIED 5, SHORTLISTED 3, INTERVIEW 2, OFFERED 3, REJECTED 3 |
| `placements` | 3 | One per OFFERED application (12, 12, 8 LPA) |
| `notices` | 3 | Titles start with `[DEMO]` |
| `users` | **0** | Not touched — the TPO/admin account and all passwords stay exactly as they are |

### Fields the application does not have
The schema has no columns for degree, personal email, account status, company location,
job type or drive status. Instead of changing the schema, the company's head-office city is
written in its description, and each job description starts with
`Job type: … · Drive status: …`. Open/closed is also visible from the application deadline.

### Status mapping
The app supports `APPLIED`, `SHORTLISTED`, `INTERVIEW`, `OFFERED`, `REJECTED`.
"Under review" → `SHORTLISTED`/`INTERVIEW`; "Selected" → `OFFERED` + a placement record.

## Safety

- Everything runs in **one transaction**. If any statement fails, nothing is saved
  (tested: PostgreSQL rolls back even when the tool does not stop on errors).
- A **schema guard** runs first and aborts if any expected table/column is missing.
- **Idempotent:** each row is inserted only if it is not there yet. Running the seed again adds 0 rows.
- **No** `DROP`, `TRUNCATE`, `DELETE`, `ALTER`, or `UPDATE` of existing rows. Existing users,
  students, applications and the admin account are never modified.
- **No passwords and no credentials** are in these files. The database URL is read from an
  environment variable on your machine.
- Before `COMMIT`, the script re-checks that every demo application meets the job's eligibility
  rules and that every placement belongs to an `OFFERED` application.

## How to run (Windows PowerShell)

### 1. Install the `psql` client (once)
Download the PostgreSQL installer from https://www.postgresql.org/download/windows/ and, in the
component list, tick **Command Line Tools** (the server itself is not needed). Then add
`C:\Program Files\PostgreSQL\<version>\bin` to PATH and reopen PowerShell. Check: `psql --version`.

*No-install alternative:* open the files in **pgAdmin** or **DBeaver** connected to the same
database and execute them as a script. Skip `01_inspect_schema.sql` there (it uses `\echo`).

### 2. Get the database URL (keep it secret)
Render Dashboard → your PostgreSQL (`placement-db`) → **Connect** → **External** → copy the
**External Database URL**. Put it in an environment variable for this PowerShell window only:

```powershell
$env:DATABASE_URL = Read-Host "Paste External Database URL"   # not saved to disk or history
```

Never commit this URL or paste it into chats, screenshots or reports.

### 3. Back up first (recommended)
```powershell
pg_dump $env:DATABASE_URL -Fc -f "placement_backup_$(Get-Date -Format yyyyMMdd_HHmm).dump"
```

### 4. Inspect, seed, validate
```powershell
cd <your Java_full_stack folder>\scripts\demo-data
psql $env:DATABASE_URL -f 01_inspect_schema.sql
psql $env:DATABASE_URL -v ON_ERROR_STOP=1 -f 02_seed_demo_data.sql
psql $env:DATABASE_URL -f 03_validate_demo_data.sql
```

The seed ends with a summary (10 / 5 / 5 / 16 / 3 / 3). Every validation row should say **PASS**.
If the seed stops with `Schema differs from the application entities`, nothing was inserted;
send the output of `01_inspect_schema.sql` (it contains no personal data or secrets).

Running the seed again is safe: it prints `INSERT 0 0` for every table.

### 5. Clear the variable
```powershell
Remove-Item Env:DATABASE_URL
```

## Demo student logins

No accounts or passwords are created by SQL. To log in as a demo student, open the portal's
**Register** page and register with one of the demo emails below and a password of your choice.
The backend sees that a student profile with that email already exists and **links the new
account to it automatically**, hashing the password with the application's own BCrypt encoder.

| Student | Email | Branch | CGPA | Backlogs |
|---|---|---|---|---|
| Aarav Kulkarni | aarav.kulkarni@demo.placement.example | CSE | 8.9 | 0 |
| Ananya Reddy | ananya.reddy@demo.placement.example | CSE | 9.2 | 0 |
| Rohan Hegde | rohan.hegde@demo.placement.example | CSE | 7.4 | 1 |
| Sneha Iyer | sneha.iyer@demo.placement.example | ISE | 8.3 | 0 |
| Karthik Gowda | karthik.gowda@demo.placement.example | ISE | 6.8 | 0 |
| Meghana Rao | meghana.rao@demo.placement.example | ECE | 8.1 | 0 |
| Vikram Shetty | vikram.shetty@demo.placement.example | ECE | 7.2 | 2 |
| Pooja Nair | pooja.nair@demo.placement.example | EEE | 7.9 | 0 |
| Harsha Patil | harsha.patil@demo.placement.example | EEE | 6.5 | 1 |
| Nikhil Bhat | nikhil.bhat@demo.placement.example | MECH | 7.6 | 0 |

Good accounts for a demo: **Aarav** (placed at Nimbus, 12 LPA), **Sneha** (placed + still
interviewing at Kaveri), **Karthik** (only eligible for the 4 LPA drive — shows "Not eligible"
reasons on the other jobs).

## Companies and jobs

| Company (Demo) | Job | CTC | Location | Min CGPA | Max backlogs | Branches | Deadline | Drive |
|---|---|---|---|---|---|---|---|---|
| Nimbus Softworks | Associate Software Engineer | 12 LPA | Bengaluru | 8.0 | 0 | CSE, ISE | 2026-11-28 | Completed |
| Kaveri Analytics | Data Engineer Trainee | 10 LPA | Hyderabad | 7.5 | 0 | CSE, ISE, ECE | 2026-12-22 | Open |
| Deccan Electronics | Embedded Software Engineer | 8 LPA | Mysuru | 7.0 | 1 | ECE, EEE | 2026-11-30 | Completed |
| Tunga Power Systems | Graduate Engineer Trainee | 6 LPA | Ballari | 6.5 | 1 | EEE, MECH | 2026-12-28 | Open |
| Western Ghats Motors | Service & Support Engineer | 4 LPA | Mangaluru | 6.0 | 2 | all five | 2027-01-10 | Open |

Placements: Aarav Kulkarni and Sneha Iyer → Nimbus Softworks (12 LPA, joining 2027-07-01);
Meghana Rao → Deccan Electronics (8 LPA, joining 2027-07-15).

## Finding or removing demo data later

All demo rows can be found with the markers above (e.g. `email LIKE '%@demo.placement.example'`,
`name LIKE '% (Demo)'`, `description LIKE '[DEMO]%'`, `title LIKE '[DEMO]%'`). No removal script
is included on purpose; if you need one, ask for it and back up first.
