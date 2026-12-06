# API Documentation

Campus Placement Portal REST API — https://github.com/Sarvesh1502/Java_full_stack

- **Base URL (local):** `http://localhost:8080/api`
- **Base URL (Render):** `https://<your-backend>.onrender.com/api`
- **Format:** JSON (`Content-Type: application/json`), except CSV upload (`multipart/form-data`)
- **Dates:** `yyyy-MM-dd` (e.g. `2027-01-31`); timestamps are ISO-8601 UTC.
- **Auth:** `Authorization: Bearer <token>` (token from `/auth/login` or `/auth/register`, valid 24 h by default)

## Roles and access rules

| Symbol | Meaning |
|---|---|
| 🌐 Public | No token needed |
| 🔑 Any | Any logged-in user (STUDENT or TPO) |
| 🎓 Own | STUDENT may access **only their own** record; TPO may access any |
| 🛡 TPO | Placement officer only |
| 🏢 Company | Company recruiter account (created by a TPO, linked to one company) |

Students are identified by the `studentId` stored in their token. Ownership is checked on
the server, so changing an id in the URL or body returns `403`.

## Error format

Every error is JSON — never a stack trace:

```json
{ "timestamp": "2026-12-05T09:30:00Z", "status": 409, "error": "Student has already applied to this job" }
```

Validation errors (`400`) add field details:

```json
{ "timestamp": "...", "status": 400, "error": "Validation failed",
  "fieldErrors": { "email": "email must be valid", "cgpa": "cgpa must be <= 10" } }
```

| Status | When |
|---|---|
| 400 | Validation failed, malformed JSON, bad parameter, business rule (e.g. deadline passed) |
| 401 | No/invalid/expired token on a protected endpoint; wrong email or password on login |
| 403 | Logged in but not allowed (wrong role or someone else's data) |
| 404 | Record or endpoint not found |
| 405 / 415 | Wrong HTTP method / content type |
| 409 | Duplicate (email, roll number, application, placement) or record still referenced |
| 413 | Upload larger than 5 MB |
| 422 | Student not eligible for the job (message lists every failed criterion) |
| 500 | Unexpected server error (details are only in server logs) |
| 503 | `/health` when the database is unreachable |

---

## 1. Health

### `GET /health` 🌐

```json
200 { "status": "UP", "service": "campus-placement-portal", "database": "UP", "timestamp": "2026-12-05T09:30:00Z" }
503 { "status": "DEGRADED", "service": "campus-placement-portal", "database": "DOWN", "timestamp": "..." }
```

---

## 2. Authentication — `/auth`

### `POST /auth/register` 🌐 (STUDENT) · 🛡 (TPO accounts)

Creates an account and returns a token. Public callers can only create **STUDENT** accounts.
Sending `"role": "TPO"` requires a TPO token. If a student profile with the same email already
exists (added by the TPO or via CSV), the new account is linked to it; otherwise `name` creates one.

| Field | Type | Rules |
|---|---|---|
| `email` | string | required, valid email, unique |
| `password` | string | required, 6–100 chars |
| `name` | string | max 120; used to create the student profile |
| `role` | `STUDENT` \| `TPO` | optional, default `STUDENT` |
| `studentId` | number | optional; only accepted if that profile has the same email |

```json
POST /api/auth/register
{ "email": "aarav.sharma@demo.edu", "password": "secret123", "name": "Aarav Sharma" }

201 { "token": "eyJhbGciOiJIUzI1NiJ9...", "email": "aarav.sharma@demo.edu", "role": "STUDENT", "studentId": 12 }
```

Errors: `400` validation · `403` role TPO without TPO token · `409` email already registered.

Create another TPO (as a TPO):

```http
POST /api/auth/register
Authorization: Bearer <tpo token>

{ "email": "officer2@college.edu", "password": "Str0ngPass!", "role": "TPO" }
```

### `POST /auth/login` 🌐

```json
{ "email": "tpo@demo.edu", "password": "password123" }

200 { "token": "eyJ...", "email": "tpo@demo.edu", "role": "TPO", "studentId": null }
401 { "status": 401, "error": "Invalid email or password", ... }
```

### `POST /auth/complete-profile` 🔑 (STUDENT without a linked profile)

```json
{ "name": "Diya Patel", "branch": "CSE", "rollNumber": "R27CS002" }

200 { "token": "<new token containing studentId>", "email": "...", "role": "STUDENT", "studentId": 13 }
```

Errors: `409` if not a student account or already linked.

---

## 3. Students — `/students`

Student object:

```json
{ "id": 12, "name": "Aarav Sharma", "email": "aarav.sharma@demo.edu", "phone": "9000000001",
  "rollNumber": "R27CS001", "branch": "CSE", "graduationYear": 2027, "cgpa": 8.6, "backlogs": 0,
  "skills": ["Java", "SQL", "Angular"], "resumeUrl": "https://drive.example.com/aarav.pdf",
  "createdAt": "2026-12-01T10:00:00Z" }
```

| Method & path | Access | Description |
|---|---|---|
| `GET /students` | 🛡 | List all students |
| `GET /students/{id}` | 🎓 Own | One student |
| `POST /students` | 🛡 | Create |
| `PUT /students/{id}` | 🎓 Own | TPO: full update. Student: only `phone`, `skills`, `resumeUrl` are applied; other fields are ignored |
| `DELETE /students/{id}` | 🛡 | Delete (409 if the student has applications) |
| `POST /students/bulk-import` | 🛡 | CSV import |
| `GET /students/{id}/recommendations?limit=5` | 🎓 Own | Job recommendations (limit 1–50) |

Create/update body (`StudentDto`):

| Field | Rules |
|---|---|
| `name` | required, ≤120 |
| `email` | required, valid, unique |
| `phone` | ≤20 |
| `rollNumber` | ≤40, unique when given |
| `branch` | free text, e.g. `CSE` |
| `graduationYear` | 1990–2100 |
| `cgpa` | 0.0–10.0 |
| `backlogs` | ≥0 (default 0) |
| `skills` | array of strings (trimmed, duplicates removed) |
| `resumeUrl` | must start with `http://` or `https://`, ≤500 |

```json
POST /api/students
{ "name": "Meera Iyer", "email": "meera.iyer@demo.edu", "rollNumber": "R27EC004", "branch": "ECE",
  "graduationYear": 2027, "cgpa": 8.1, "backlogs": 0, "skills": ["Embedded C", "IoT"] }
→ 201 <Student>      409 duplicate email/roll number      400 validation
```

### CSV import — `POST /students/bulk-import` 🛡

`multipart/form-data`, field name **`file`**, `.csv`, max 5 MB, max 5000 rows. Header (first two columns are checked):

```text
name,email,phone,rollNumber,branch,graduationYear,cgpa,backlogs,skills
"Rao, Kiran",kiran.rao@demo.edu,9000000003,R27IS003,ISE,2027,7.2,1,JavaScript|React|Node.js
```

Skills are separated by `|`. Quoted fields may contain commas. Each row is validated (name,
email format, unique email/roll number in DB *and* within the file, numeric cgpa 0–10,
backlogs ≥0, year 1990–2100) and saved independently — invalid rows are reported, valid rows are kept.

```json
200 { "imported": 4, "skipped": 1, "errors": ["Row 6: invalid email (not-an-email)"] }
400 { "error": "Invalid CSV header. Expected: name,email,phone,..." }
```

PowerShell example:

```powershell
curl.exe -X POST "$api/students/bulk-import" -H "Authorization: Bearer $token" -F "file=@scripts/sample-students.csv"
```

### Recommendations — `GET /students/{id}/recommendations?limit=10` 🎓 Own

Only jobs whose deadline has not passed. Sorted: eligible first, then `matchScore`
(share of the job's required skills the student has), then package.

```json
200 [ {
  "job": { "id": 3, "title": "Backend Developer", "company": { "id": 1, "name": "Acme Technologies" }, "ctcLpa": 9.5, "...": "..." },
  "matchScore": 0.67,
  "eligible": false,
  "matchedSkills": ["Java", "SQL"],
  "missingSkills": ["Docker"],
  "ineligibilityReasons": ["minimum CGPA is 8.0 (yours is 7.2)"]
} ]
```

---

## 4. Companies — `/companies`

| Method & path | Access |
|---|---|
| `GET /companies`, `GET /companies/{id}` | 🌐 |
| `POST /companies`, `PUT /companies/{id}`, `DELETE /companies/{id}` | 🛡 |

```json
POST /api/companies
{ "name": "Acme Technologies", "industry": "Software", "website": "https://acme.example.com",
  "description": "Enterprise SaaS", "contactEmail": "hr@acme.example.com" }
→ 201 { "id": 1, "name": "Acme Technologies", ..., "createdAt": "..." }
```

Rules: `name` required ≤150, `contactEmail` valid email, `description` ≤2000.
`DELETE` → `204`, or `409` if jobs still reference the company.

---

## 5. Jobs — `/jobs`

| Method & path | Access |
|---|---|
| `GET /jobs`, `GET /jobs/{id}` | 🌐 |
| `POST /jobs`, `PUT /jobs/{id}`, `DELETE /jobs/{id}` | 🛡 |

```json
POST /api/jobs
{ "companyId": 1, "title": "Backend Developer", "description": "Spring Boot microservices",
  "location": "Bengaluru", "ctcLpa": 9.5, "openings": 4, "applicationDeadline": "2027-01-31",
  "minCgpa": 7.0, "maxBacklogs": 0, "eligibleBranches": ["CSE", "ISE"],
  "eligibleGraduationYear": 2027, "requiredSkills": ["Java", "Spring Boot", "SQL"] }
→ 201 { "id": 3, "company": { "id": 1, "name": "Acme Technologies", ... }, "title": "Backend Developer", ... }
```

Rules: `companyId` required (404 if missing), `title` required ≤150, `ctcLpa` ≥0, `openings` ≥1,
`minCgpa` 0–10, `maxBacklogs` ≥0, graduation year 1990–2100. Omitted eligibility fields mean "no restriction".
`DELETE` → `204`, or `409` if applications exist.

---

## 6. Applications — `/applications`

Status values: `APPLIED`, `SHORTLISTED`, `INTERVIEW`, `OFFERED`, `REJECTED`.

| Method & path | Access | Description |
|---|---|---|
| `GET /applications?studentId=&jobId=` | 🔑 | TPO: all (optional filters). Student: always only their own |
| `GET /applications/{id}` | 🎓 Own | One application |
| `POST /applications` | 🔑 | Apply (students for themselves; TPO on behalf of a student) |
| `PUT /applications/{id}/status` | 🛡 | Change status |
| `DELETE /applications/{id}` | 🎓 Own | Withdraw (students: only while APPLIED/SHORTLISTED) |

Apply:

```json
POST /api/applications            (student token — studentId optional)
{ "jobId": 3 }

POST /api/applications            (TPO token — studentId required)
{ "studentId": 12, "jobId": 3 }

201 { "id": 40, "student": { "id": 12, ... }, "job": { "id": 3, ... }, "status": "APPLIED",
      "appliedAt": "...", "updatedAt": "..." }
```

Server-side checks, in order: job & student exist (404) → not already applied (409) →
deadline not passed (400) → eligibility (422, e.g. `"Not eligible for this job: minimum CGPA is 7.0 (yours is 6.5); open only to branches CSE, ISE"`).
A database unique constraint on (student, job) also prevents duplicates.

Status update:

```json
PUT /api/applications/40/status
{ "status": "SHORTLISTED" }
→ 200 <JobApplication>
```

Withdraw: `204`; `400` if already past SHORTLISTED (students); `409` if a placement exists.

---

## 7. Placements — `/placements`

| Method & path | Access |
|---|---|
| `GET /placements`, `GET /placements/{id}` | 🔑 |
| `POST /placements`, `PUT /placements/{id}`, `DELETE /placements/{id}` | 🛡 |

```json
POST /api/placements
{ "applicationId": 40, "packageLpa": 9.5, "offerDate": "2026-12-01", "joiningDate": "2027-07-01" }
→ 201 { "id": 7, "application": { ...student, job, company... }, "packageLpa": 9.5,
        "offerDate": "2026-12-01", "joiningDate": "2027-07-01", "createdAt": "..." }
```

Creating a placement sets the application status to `OFFERED`. Errors: `404` application,
`409` placement already exists, `400` rejected application or joining date before offer date,
`400` negative package.

---

## 8. Dashboard — `/dashboard`

### `GET /dashboard/stats` 🛡

```json
200 {
  "totalStudents": 120, "totalCompanies": 14, "totalJobs": 22,
  "totalApplications": 310, "totalPlacements": 48,
  "applicationsByStatus": { "APPLIED": 150, "SHORTLISTED": 60, "INTERVIEW": 30, "OFFERED": 48, "REJECTED": 22 },
  "placedStudents": 45, "placementRate": 37.5,
  "averagePackageLpa": 7.84, "highestPackageLpa": 24.0, "openJobs": 9,
  "placementsByCompany": { "Acme Technologies": 10, "Globex Finance": 6 },
  "placementsByBranch": { "CSE": 30, "ECE": 8, "ISE": 7 }
}
```

`placementRate` = % of students with at least one placement. Package fields are `null` when no placement has a package.

---

## 9. Notices — `/notices`

| Method & path | Access |
|---|---|
| `GET /notices` (newest first) | 🌐 |
| `POST /notices` | 🛡 |
| `DELETE /notices/{id}` | 🛡 |

```json
POST /api/notices
{ "title": "Acme drive on 15 Jan", "body": "Eligible CSE/ISE students report to Seminar Hall 2 at 9 AM." }
→ 201 { "id": 5, "title": "...", "body": "...", "postedBy": "tpo@demo.edu", "createdAt": "..." }
```

Rules: `title` required ≤200, `body` required ≤4000.

---

## 9a. Job opportunity posts & likes — `/opportunities`

Posts are the existing jobs (same `jobs` table, same ids) plus employment type, external
apply link and publisher. Every job — including ones created from the Jobs page or the demo
seed — appears in the feed.

| Method & path | Access | Description |
|---|---|---|
| `GET /opportunities` | 🌐 | Feed, newest first. With a token, `likedByMe`/`canManage` reflect the caller |
| `GET /opportunities/{id}` | 🌐 | One post |
| `POST /opportunities` | 🛡 / 🏢 | Create. Students → **403**, no token → **401** |
| `PUT /opportunities/{id}` | 🛡 any post · 🏢 own company's posts | Edit (eligibility rules are left untouched) |
| `DELETE /opportunities/{id}` | 🛡 any post · 🏢 own company's posts | Delete (409 if students applied); its likes are removed |
| `POST /opportunities/{id}/like` | 🔑 | Like (idempotent) |
| `DELETE /opportunities/{id}/like` | 🔑 | Unlike (idempotent) |

Request body (create/edit):

| Field | Rules |
|---|---|
| `companyId` | required for TPO; ignored for company accounts (always their own company) |
| `title` | required, ≤150 |
| `description` | required, ≤4000 |
| `requiredSkills` | array, ≤20 items, each ≤50 chars (trimmed, case-insensitive duplicates removed) |
| `ctcLpa` | required, 0–200 |
| `location` | required, ≤100 |
| `employmentType` | `FULL_TIME` \| `INTERNSHIP` \| `INTERNSHIP_PPO` \| `PART_TIME` \| `CONTRACT` |
| `applicationDeadline` | required `yyyy-MM-dd`; not in the past (an existing past deadline may be kept on edit) |
| `openings` | required, 1–10000 |
| `externalApplyUrl` | optional, `http(s)://…`, ≤500 |

```json
POST /api/opportunities          (TPO token)
{ "companyId": 2, "title": "Data Engineer Trainee", "description": "ETL pipelines in Python and SQL.",
  "requiredSkills": ["Python", "SQL"], "ctcLpa": 10, "location": "Hyderabad",
  "employmentType": "FULL_TIME", "applicationDeadline": "2026-12-22", "openings": 3,
  "externalApplyUrl": "https://careers.example.com/123" }

201 { "id": 7, "title": "Data Engineer Trainee", "companyId": 2, "companyName": "Kaveri Analytics (Demo)",
      "description": "...", "requiredSkills": ["Python", "SQL"], "eligibleBranches": [], "ctcLpa": 10.0,
      "location": "Hyderabad", "employmentType": "FULL_TIME", "applicationDeadline": "2026-12-22",
      "openings": 3, "minCgpa": null, "maxBacklogs": null, "externalApplyUrl": "https://careers.example.com/123",
      "postedAt": "2026-12-06T11:20:00Z", "postedBy": "Placement Cell",
      "likeCount": 0, "likedByMe": false, "canManage": true }
```

`postedBy` is a display label ("Placement Cell" or the company name) — no account emails are
returned. Like / unlike response:

```json
POST /api/opportunities/7/like     → 200 { "jobId": 7, "likeCount": 4, "likedByMe": true }
DELETE /api/opportunities/7/like   → 200 { "jobId": 7, "likeCount": 3, "likedByMe": false }
```

Duplicate likes are impossible: the `job_likes` table has a unique constraint on
(`job_id`, `user_id`). The feed loads posts, skills, branches, like counts and the caller's likes
in a fixed number of queries (no N+1).

### Company accounts

A TPO creates a recruiter login for an existing company (UI: Companies → *Create login*):

```http
POST /api/auth/register
Authorization: Bearer <tpo token>

{ "email": "hr@acme.example", "password": "TempPass#2026", "role": "COMPANY", "companyId": 1 }
→ 201 { "token": "...", "email": "hr@acme.example", "role": "COMPANY", "studentId": null, "companyId": 1 }
```

Anyone else sending `"role": "COMPANY"` gets 403. Company accounts can publish and manage their own
company's posts and like posts; they cannot access student data, applications or the dashboard.

---

## 10. Quick reference

| Endpoint | GET | POST | PUT | DELETE |
|---|---|---|---|---|
| `/health` | 🌐 | | | |
| `/auth/register` | | 🌐 (student) / 🛡 (TPO) | | |
| `/auth/login` | | 🌐 | | |
| `/auth/complete-profile` | | 🔑 | | |
| `/students` | 🛡 | 🛡 | | |
| `/students/{id}` | 🎓 | | 🎓 | 🛡 |
| `/students/bulk-import` | | 🛡 | | |
| `/students/{id}/recommendations` | 🎓 | | | |
| `/companies`, `/companies/{id}` | 🌐 | 🛡 | 🛡 | 🛡 |
| `/jobs`, `/jobs/{id}` | 🌐 | 🛡 | 🛡 | 🛡 |
| `/applications` | 🔑 (own for students) | 🔑 | | |
| `/applications/{id}` | 🎓 | | | 🎓 |
| `/applications/{id}/status` | | | 🛡 | |
| `/placements`, `/placements/{id}` | 🔑 | 🛡 | 🛡 | 🛡 |
| `/dashboard/stats` | 🛡 | | | |
| `/notices`, `/notices/{id}` | 🌐 | 🛡 | | 🛡 |
| `/opportunities`, `/opportunities/{id}` | 🌐 | 🛡 🏢 | 🛡 🏢 (own) | 🛡 🏢 (own) |
| `/opportunities/{id}/like` | | 🔑 | | 🔑 |
