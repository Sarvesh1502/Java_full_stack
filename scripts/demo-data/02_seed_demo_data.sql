-- =====================================================================
-- 02_seed_demo_data.sql  —  Campus Placement Portal demo data
-- Repository: https://github.com/Sarvesh1502/Java_full_stack
--
-- WHAT IT DOES
--   Adds clearly-marked DEMO data: 10 students, 5 companies, 5 jobs,
--   16 applications (all eligible), 3 placements (offers), 3 notices.
--
-- SAFETY
--   * One transaction: if anything fails, NOTHING is saved
--     (PostgreSQL turns the final COMMIT into ROLLBACK after an error).
--   * Idempotent: every row is inserted only if it does not exist yet
--     (matched on email / company name / company+title / unique keys),
--     so running it again adds nothing.
--   * No DROP, TRUNCATE, DELETE, ALTER or UPDATE of existing rows.
--   * Does not touch the users table: the TPO/admin account and all
--     passwords are left exactly as they are. Demo students get a login
--     by registering in the app with their demo email (the app links the
--     account to the profile and hashes the password with BCrypt).
--
-- HOW DEMO ROWS ARE MARKED
--   students:      email ends with @demo.placement.example, roll number starts with DEMO-
--   companies:     name ends with " (Demo)", website/email use .example domains
--   jobs:          description starts with "[DEMO]"
--   notices:       title starts with "[DEMO]"
--   applications / placements: only reference demo students and demo jobs
--
-- RUN
--   psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -f 02_seed_demo_data.sql
-- =====================================================================

BEGIN;

-- ---------------------------------------------------------------------
-- 0. Schema guard: stop (and roll back) if the live schema differs from
--    what the JPA entities generate. Nothing has been written yet.
-- ---------------------------------------------------------------------
DO $$
DECLARE
  expected text[][] := ARRAY[
    ['students','id'],['students','name'],['students','email'],['students','phone'],
    ['students','roll_number'],['students','branch'],['students','graduation_year'],
    ['students','cgpa'],['students','backlogs'],['students','resume_url'],['students','created_at'],
    ['student_skills','student_id'],['student_skills','skills'],
    ['companies','id'],['companies','name'],['companies','industry'],['companies','website'],
    ['companies','description'],['companies','contact_email'],['companies','created_at'],
    ['jobs','id'],['jobs','company_id'],['jobs','title'],['jobs','description'],['jobs','location'],
    ['jobs','ctc_lpa'],['jobs','openings'],['jobs','application_deadline'],['jobs','min_cgpa'],
    ['jobs','max_backlogs'],['jobs','eligible_graduation_year'],['jobs','created_at'],
    ['job_eligible_branches','job_id'],['job_eligible_branches','branch'],
    ['job_required_skills','job_id'],['job_required_skills','required_skills'],
    ['applications','id'],['applications','student_id'],['applications','job_id'],
    ['applications','status'],['applications','applied_at'],['applications','updated_at'],
    ['placements','id'],['placements','application_id'],['placements','package_lpa'],
    ['placements','offer_date'],['placements','joining_date'],['placements','created_at'],
    ['notices','id'],['notices','title'],['notices','body'],['notices','posted_by'],['notices','created_at']
  ];
  missing text := '';
  i int;
BEGIN
  FOR i IN 1 .. array_length(expected, 1) LOOP
    IF NOT EXISTS (
      SELECT 1 FROM information_schema.columns
      WHERE table_schema = 'public'
        AND table_name = expected[i][1] AND column_name = expected[i][2]
    ) THEN
      missing := missing || expected[i][1] || '.' || expected[i][2] || ' ';
    END IF;
  END LOOP;
  IF missing <> '' THEN
    RAISE EXCEPTION 'Schema differs from the application entities; nothing was inserted. Missing: %', missing;
  END IF;
END $$;

-- ---------------------------------------------------------------------
-- 1. Companies (5)
-- ---------------------------------------------------------------------
INSERT INTO companies (name, industry, website, description, contact_email, created_at)
SELECT v.name, v.industry, v.website, v.description, v.contact_email, now() - interval '40 days'
FROM (VALUES
  ('Nimbus Softworks (Demo)', 'IT Services & Product Engineering', 'https://nimbus-softworks.example',
   'Fictional demo company. Builds cloud-native enterprise software for banking and retail clients. Head office: Bengaluru, Karnataka.',
   'campus.hr@nimbus-softworks.example'),
  ('Kaveri Analytics (Demo)', 'Data Analytics & AI', 'https://kaveri-analytics.example',
   'Fictional demo company. Data engineering and analytics consultancy serving healthcare and e-commerce. Head office: Hyderabad, Telangana.',
   'talent@kaveri-analytics.example'),
  ('Deccan Electronics (Demo)', 'Embedded Systems & Electronics', 'https://deccan-electronics.example',
   'Fictional demo company. Designs embedded controllers and IoT devices for industrial automation. Head office: Mysuru, Karnataka.',
   'careers@deccan-electronics.example'),
  ('Tunga Power Systems (Demo)', 'Power & Energy', 'https://tunga-power.example',
   'Fictional demo company. Manufactures switchgear and solar inverter systems. Head office: Ballari, Karnataka.',
   'recruitment@tunga-power.example'),
  ('Western Ghats Motors (Demo)', 'Automotive', 'https://westernghats-motors.example',
   'Fictional demo company. Electric two-wheeler maker with a dealer and service network across South India. Head office: Mangaluru, Karnataka.',
   'hr@westernghats-motors.example')
) AS v(name, industry, website, description, contact_email)
WHERE NOT EXISTS (SELECT 1 FROM companies c WHERE c.name = v.name);

-- ---------------------------------------------------------------------
-- 2. Students (10) — fictional; graduating batch 2027
-- ---------------------------------------------------------------------
INSERT INTO students (name, email, phone, roll_number, branch, graduation_year, cgpa, backlogs, resume_url, created_at)
SELECT v.name, v.email, v.phone, v.roll, v.branch, 2027, v.cgpa, v.backlogs, v.resume, now() - interval '35 days'
FROM (VALUES
  ('Aarav Kulkarni', 'aarav.kulkarni@demo.placement.example', '9000010001', 'DEMO-R23CS001', 'CSE',  8.90, 0, 'https://resumes.demo.placement.example/aarav-kulkarni.pdf'),
  ('Ananya Reddy',   'ananya.reddy@demo.placement.example',   '9000010002', 'DEMO-R23CS002', 'CSE',  9.20, 0, 'https://resumes.demo.placement.example/ananya-reddy.pdf'),
  ('Rohan Hegde',    'rohan.hegde@demo.placement.example',    '9000010003', 'DEMO-R23CS003', 'CSE',  7.40, 1, 'https://resumes.demo.placement.example/rohan-hegde.pdf'),
  ('Sneha Iyer',     'sneha.iyer@demo.placement.example',     '9000010004', 'DEMO-R23IS004', 'ISE',  8.30, 0, 'https://resumes.demo.placement.example/sneha-iyer.pdf'),
  ('Karthik Gowda',  'karthik.gowda@demo.placement.example',  '9000010005', 'DEMO-R23IS005', 'ISE',  6.80, 0, 'https://resumes.demo.placement.example/karthik-gowda.pdf'),
  ('Meghana Rao',    'meghana.rao@demo.placement.example',    '9000010006', 'DEMO-R23EC006', 'ECE',  8.10, 0, 'https://resumes.demo.placement.example/meghana-rao.pdf'),
  ('Vikram Shetty',  'vikram.shetty@demo.placement.example',  '9000010007', 'DEMO-R23EC007', 'ECE',  7.20, 2, 'https://resumes.demo.placement.example/vikram-shetty.pdf'),
  ('Pooja Nair',     'pooja.nair@demo.placement.example',     '9000010008', 'DEMO-R23EE008', 'EEE',  7.90, 0, 'https://resumes.demo.placement.example/pooja-nair.pdf'),
  ('Harsha Patil',   'harsha.patil@demo.placement.example',   '9000010009', 'DEMO-R23EE009', 'EEE',  6.50, 1, 'https://resumes.demo.placement.example/harsha-patil.pdf'),
  ('Nikhil Bhat',    'nikhil.bhat@demo.placement.example',    '9000010010', 'DEMO-R23ME010', 'MECH', 7.60, 0, 'https://resumes.demo.placement.example/nikhil-bhat.pdf')
) AS v(name, email, phone, roll, branch, cgpa, backlogs, resume)
WHERE NOT EXISTS (SELECT 1 FROM students s WHERE lower(s.email) = lower(v.email))
  AND NOT EXISTS (SELECT 1 FROM students s WHERE s.roll_number = v.roll);

INSERT INTO student_skills (student_id, skills)
SELECT s.id, v.skill
FROM (VALUES
  ('aarav.kulkarni@demo.placement.example', 'Java'), ('aarav.kulkarni@demo.placement.example', 'Spring Boot'),
  ('aarav.kulkarni@demo.placement.example', 'SQL'),  ('aarav.kulkarni@demo.placement.example', 'Angular'),
  ('ananya.reddy@demo.placement.example', 'Python'), ('ananya.reddy@demo.placement.example', 'Machine Learning'),
  ('ananya.reddy@demo.placement.example', 'SQL'),    ('ananya.reddy@demo.placement.example', 'Data Analysis'),
  ('rohan.hegde@demo.placement.example', 'JavaScript'), ('rohan.hegde@demo.placement.example', 'React'),
  ('rohan.hegde@demo.placement.example', 'Node.js'),
  ('sneha.iyer@demo.placement.example', 'Java'), ('sneha.iyer@demo.placement.example', 'Spring Boot'),
  ('sneha.iyer@demo.placement.example', 'SQL'),  ('sneha.iyer@demo.placement.example', 'Docker'),
  ('karthik.gowda@demo.placement.example', 'Python'), ('karthik.gowda@demo.placement.example', 'Django'),
  ('karthik.gowda@demo.placement.example', 'SQL'),
  ('meghana.rao@demo.placement.example', 'Embedded C'), ('meghana.rao@demo.placement.example', 'IoT'),
  ('meghana.rao@demo.placement.example', 'MATLAB'),     ('meghana.rao@demo.placement.example', 'Python'),
  ('vikram.shetty@demo.placement.example', 'Verilog'), ('vikram.shetty@demo.placement.example', 'VLSI Design'),
  ('vikram.shetty@demo.placement.example', 'C'),
  ('pooja.nair@demo.placement.example', 'MATLAB'), ('pooja.nair@demo.placement.example', 'PLC'),
  ('pooja.nair@demo.placement.example', 'Power Systems'), ('pooja.nair@demo.placement.example', 'Python'),
  ('harsha.patil@demo.placement.example', 'PLC'), ('harsha.patil@demo.placement.example', 'AutoCAD'),
  ('nikhil.bhat@demo.placement.example', 'AutoCAD'), ('nikhil.bhat@demo.placement.example', 'SolidWorks'),
  ('nikhil.bhat@demo.placement.example', 'CATIA'),   ('nikhil.bhat@demo.placement.example', 'Python')
) AS v(email, skill)
JOIN students s ON lower(s.email) = v.email
WHERE NOT EXISTS (SELECT 1 FROM student_skills k WHERE k.student_id = s.id AND k.skills = v.skill);

-- ---------------------------------------------------------------------
-- 3. Jobs / placement drives (5). Today = 2026-12-05 for this demo:
--    two drives are completed (deadline passed, results declared),
--    three are open for applications.
--    The app has no separate "job type" / "drive status" columns, so
--    they are stated at the top of each description.
-- ---------------------------------------------------------------------
INSERT INTO jobs (company_id, title, description, location, ctc_lpa, openings, application_deadline,
                  min_cgpa, max_backlogs, eligible_graduation_year, created_at)
SELECT c.id, v.title, v.description, v.location, v.ctc, v.openings, v.deadline::date,
       v.min_cgpa, v.max_backlogs, 2027, now() - v.age
FROM (VALUES
  ('Nimbus Softworks (Demo)', 'Associate Software Engineer',
   '[DEMO] Job type: Full-time · Drive status: Completed — results declared. Build and maintain Spring Boot microservices and Angular front-ends for enterprise clients. Rounds: online test, technical interview, HR interview. 6-month training period in Bengaluru.',
   'Bengaluru', 12.0, 4, '2026-11-28', 8.0, 0, interval '30 days'),
  ('Kaveri Analytics (Demo)', 'Data Engineer Trainee',
   '[DEMO] Job type: Full-time · Drive status: Open — interviews in progress. Design ETL pipelines in Python and SQL, build dashboards and support data-quality checks. Rounds: aptitude test, SQL/Python test, technical interview.',
   'Hyderabad', 10.0, 3, '2026-12-22', 7.5, 0, interval '15 days'),
  ('Deccan Electronics (Demo)', 'Embedded Software Engineer',
   '[DEMO] Job type: Full-time · Drive status: Completed — results declared. Firmware development in Embedded C for IoT controllers, board bring-up and testing with MATLAB tools. Rounds: written test, lab practical, technical interview.',
   'Mysuru', 8.0, 2, '2026-11-30', 7.0, 1, interval '28 days'),
  ('Tunga Power Systems (Demo)', 'Graduate Engineer Trainee',
   '[DEMO] Job type: Full-time (with 1-year traineeship) · Drive status: Open — shortlisting. Work on PLC-based control panels, switchgear design drawings in AutoCAD and site commissioning.',
   'Ballari', 6.0, 5, '2026-12-28', 6.5, 1, interval '10 days'),
  ('Western Ghats Motors (Demo)', 'Service & Support Engineer',
   '[DEMO] Job type: Full-time · Drive status: Open — accepting applications. Support dealer workshops with diagnostics of electric two-wheelers, customer escalations and field reports. Open to all branches.',
   'Mangaluru', 4.0, 8, '2027-01-10', 6.0, 2, interval '5 days')
) AS v(company, title, description, location, ctc, openings, deadline, min_cgpa, max_backlogs, age)
JOIN companies c ON c.name = v.company
WHERE NOT EXISTS (SELECT 1 FROM jobs j WHERE j.company_id = c.id AND j.title = v.title);

INSERT INTO job_eligible_branches (job_id, branch)
SELECT j.id, v.branch
FROM (VALUES
  ('Nimbus Softworks (Demo)', 'Associate Software Engineer', 'CSE'),
  ('Nimbus Softworks (Demo)', 'Associate Software Engineer', 'ISE'),
  ('Kaveri Analytics (Demo)', 'Data Engineer Trainee', 'CSE'),
  ('Kaveri Analytics (Demo)', 'Data Engineer Trainee', 'ISE'),
  ('Kaveri Analytics (Demo)', 'Data Engineer Trainee', 'ECE'),
  ('Deccan Electronics (Demo)', 'Embedded Software Engineer', 'ECE'),
  ('Deccan Electronics (Demo)', 'Embedded Software Engineer', 'EEE'),
  ('Tunga Power Systems (Demo)', 'Graduate Engineer Trainee', 'EEE'),
  ('Tunga Power Systems (Demo)', 'Graduate Engineer Trainee', 'MECH'),
  ('Western Ghats Motors (Demo)', 'Service & Support Engineer', 'CSE'),
  ('Western Ghats Motors (Demo)', 'Service & Support Engineer', 'ISE'),
  ('Western Ghats Motors (Demo)', 'Service & Support Engineer', 'ECE'),
  ('Western Ghats Motors (Demo)', 'Service & Support Engineer', 'EEE'),
  ('Western Ghats Motors (Demo)', 'Service & Support Engineer', 'MECH')
) AS v(company, title, branch)
JOIN companies c ON c.name = v.company
JOIN jobs j ON j.company_id = c.id AND j.title = v.title
WHERE NOT EXISTS (SELECT 1 FROM job_eligible_branches b WHERE b.job_id = j.id AND b.branch = v.branch);

INSERT INTO job_required_skills (job_id, required_skills)
SELECT j.id, v.skill
FROM (VALUES
  ('Nimbus Softworks (Demo)', 'Associate Software Engineer', 'Java'),
  ('Nimbus Softworks (Demo)', 'Associate Software Engineer', 'Spring Boot'),
  ('Nimbus Softworks (Demo)', 'Associate Software Engineer', 'SQL'),
  ('Kaveri Analytics (Demo)', 'Data Engineer Trainee', 'Python'),
  ('Kaveri Analytics (Demo)', 'Data Engineer Trainee', 'SQL'),
  ('Kaveri Analytics (Demo)', 'Data Engineer Trainee', 'Data Analysis'),
  ('Deccan Electronics (Demo)', 'Embedded Software Engineer', 'Embedded C'),
  ('Deccan Electronics (Demo)', 'Embedded Software Engineer', 'IoT'),
  ('Deccan Electronics (Demo)', 'Embedded Software Engineer', 'MATLAB'),
  ('Tunga Power Systems (Demo)', 'Graduate Engineer Trainee', 'PLC'),
  ('Tunga Power Systems (Demo)', 'Graduate Engineer Trainee', 'AutoCAD'),
  ('Tunga Power Systems (Demo)', 'Graduate Engineer Trainee', 'MATLAB'),
  ('Western Ghats Motors (Demo)', 'Service & Support Engineer', 'Python'),
  ('Western Ghats Motors (Demo)', 'Service & Support Engineer', 'AutoCAD'),
  ('Western Ghats Motors (Demo)', 'Service & Support Engineer', 'C')
) AS v(company, title, skill)
JOIN companies c ON c.name = v.company
JOIN jobs j ON j.company_id = c.id AND j.title = v.title
WHERE NOT EXISTS (SELECT 1 FROM job_required_skills r WHERE r.job_id = j.id AND r.required_skills = v.skill);

-- ---------------------------------------------------------------------
-- 4. Applications (16) — every pair below meets the job's criteria
--    (checked again in section 7 before COMMIT).
--    Statuses supported by the app: APPLIED, SHORTLISTED, INTERVIEW,
--    OFFERED (= selected), REJECTED.
-- ---------------------------------------------------------------------
INSERT INTO applications (student_id, job_id, status, applied_at, updated_at)
SELECT s.id, j.id, v.status, now() - v.applied_ago, now() - v.updated_ago
FROM (VALUES
  -- Nimbus Softworks: drive completed
  ('aarav.kulkarni@demo.placement.example', 'Nimbus Softworks (Demo)', 'Associate Software Engineer', 'OFFERED',     interval '26 days', interval '3 days'),
  ('sneha.iyer@demo.placement.example',     'Nimbus Softworks (Demo)', 'Associate Software Engineer', 'OFFERED',     interval '25 days', interval '3 days'),
  ('ananya.reddy@demo.placement.example',   'Nimbus Softworks (Demo)', 'Associate Software Engineer', 'REJECTED',    interval '25 days', interval '3 days'),
  -- Kaveri Analytics: open, interviews in progress
  ('ananya.reddy@demo.placement.example',   'Kaveri Analytics (Demo)', 'Data Engineer Trainee',       'SHORTLISTED', interval '12 days', interval '2 days'),
  ('sneha.iyer@demo.placement.example',     'Kaveri Analytics (Demo)', 'Data Engineer Trainee',       'INTERVIEW',   interval '12 days', interval '1 day'),
  ('meghana.rao@demo.placement.example',    'Kaveri Analytics (Demo)', 'Data Engineer Trainee',       'APPLIED',     interval '4 days',  interval '4 days'),
  -- Deccan Electronics: drive completed
  ('meghana.rao@demo.placement.example',    'Deccan Electronics (Demo)', 'Embedded Software Engineer', 'OFFERED',    interval '24 days', interval '2 days'),
  ('pooja.nair@demo.placement.example',     'Deccan Electronics (Demo)', 'Embedded Software Engineer', 'REJECTED',   interval '24 days', interval '2 days'),
  -- Tunga Power Systems: open, shortlisting
  ('pooja.nair@demo.placement.example',     'Tunga Power Systems (Demo)', 'Graduate Engineer Trainee', 'SHORTLISTED', interval '8 days', interval '1 day'),
  ('nikhil.bhat@demo.placement.example',    'Tunga Power Systems (Demo)', 'Graduate Engineer Trainee', 'INTERVIEW',   interval '8 days', interval '1 day'),
  ('harsha.patil@demo.placement.example',   'Tunga Power Systems (Demo)', 'Graduate Engineer Trainee', 'APPLIED',     interval '6 days', interval '6 days'),
  -- Western Ghats Motors: open
  ('rohan.hegde@demo.placement.example',    'Western Ghats Motors (Demo)', 'Service & Support Engineer', 'SHORTLISTED', interval '4 days', interval '1 day'),
  ('karthik.gowda@demo.placement.example',  'Western Ghats Motors (Demo)', 'Service & Support Engineer', 'APPLIED',     interval '3 days', interval '3 days'),
  ('vikram.shetty@demo.placement.example',  'Western Ghats Motors (Demo)', 'Service & Support Engineer', 'APPLIED',     interval '3 days', interval '3 days'),
  ('harsha.patil@demo.placement.example',   'Western Ghats Motors (Demo)', 'Service & Support Engineer', 'REJECTED',    interval '4 days', interval '1 day'),
  ('nikhil.bhat@demo.placement.example',    'Western Ghats Motors (Demo)', 'Service & Support Engineer', 'APPLIED',     interval '2 days', interval '2 days')
) AS v(email, company, title, status, applied_ago, updated_ago)
JOIN students s ON lower(s.email) = v.email
JOIN companies c ON c.name = v.company
JOIN jobs j ON j.company_id = c.id AND j.title = v.title
WHERE NOT EXISTS (SELECT 1 FROM applications a WHERE a.student_id = s.id AND a.job_id = j.id);

-- ---------------------------------------------------------------------
-- 5. Placements (3) — one per OFFERED demo application
-- ---------------------------------------------------------------------
INSERT INTO placements (application_id, package_lpa, offer_date, joining_date, created_at)
SELECT a.id, v.pkg, v.offer::date, v.joining::date, now() - interval '2 days'
FROM (VALUES
  ('aarav.kulkarni@demo.placement.example', 'Nimbus Softworks (Demo)',   'Associate Software Engineer', 12.0, '2026-12-02', '2027-07-01'),
  ('sneha.iyer@demo.placement.example',     'Nimbus Softworks (Demo)',   'Associate Software Engineer', 12.0, '2026-12-02', '2027-07-01'),
  ('meghana.rao@demo.placement.example',    'Deccan Electronics (Demo)', 'Embedded Software Engineer',   8.0, '2026-12-03', '2027-07-15')
) AS v(email, company, title, pkg, offer, joining)
JOIN students s ON lower(s.email) = v.email
JOIN companies c ON c.name = v.company
JOIN jobs j ON j.company_id = c.id AND j.title = v.title
JOIN applications a ON a.student_id = s.id AND a.job_id = j.id AND a.status = 'OFFERED'
WHERE NOT EXISTS (SELECT 1 FROM placements p WHERE p.application_id = a.id);

-- ---------------------------------------------------------------------
-- 6. Notices / announcements (3)
-- ---------------------------------------------------------------------
INSERT INTO notices (title, body, posted_by, created_at)
SELECT v.title, v.body, 'Placement Cell (demo data)', now() - v.age
FROM (VALUES
  ('[DEMO] Nimbus Softworks results declared',
   'Congratulations to the students selected for the Associate Software Engineer role (12 LPA). Offer letters have been emailed; please confirm acceptance with the placement cell by 15 December.',
   interval '3 days'),
  ('[DEMO] Kaveri Analytics technical interviews',
   'Shortlisted candidates for the Data Engineer Trainee role will be interviewed online on 10 December from 10:00 AM. Keep your resume link updated in My Profile.',
   interval '1 day'),
  ('[DEMO] Western Ghats Motors drive open to all branches',
   'Applications for Service & Support Engineer (4 LPA, Mangaluru) are open until 10 January 2027. Students with up to 2 backlogs and CGPA 6.0+ are eligible.',
   interval '6 hours')
) AS v(title, body, age)
WHERE NOT EXISTS (SELECT 1 FROM notices n WHERE n.title = v.title);

-- ---------------------------------------------------------------------
-- 7. Consistency checks before COMMIT (any failure => full rollback)
-- ---------------------------------------------------------------------
DO $$
DECLARE
  bad int;
BEGIN
  -- every demo application satisfies the job's eligibility rules
  SELECT count(*) INTO bad
  FROM applications a
  JOIN students s ON s.id = a.student_id
  JOIN jobs j ON j.id = a.job_id
  WHERE s.email LIKE '%@demo.placement.example'
    AND ( (j.min_cgpa IS NOT NULL AND (s.cgpa IS NULL OR s.cgpa < j.min_cgpa))
       OR (j.max_backlogs IS NOT NULL AND coalesce(s.backlogs, 0) > j.max_backlogs)
       OR (j.eligible_graduation_year IS NOT NULL AND s.graduation_year IS DISTINCT FROM j.eligible_graduation_year)
       OR (EXISTS (SELECT 1 FROM job_eligible_branches b WHERE b.job_id = j.id)
           AND NOT EXISTS (SELECT 1 FROM job_eligible_branches b
                           WHERE b.job_id = j.id AND upper(trim(b.branch)) = upper(trim(s.branch)))) );
  IF bad > 0 THEN
    RAISE EXCEPTION '% demo application(s) violate eligibility rules; rolled back', bad;
  END IF;

  -- every demo placement belongs to an OFFERED application, dates in order
  SELECT count(*) INTO bad
  FROM placements p
  JOIN applications a ON a.id = p.application_id
  JOIN students s ON s.id = a.student_id
  WHERE s.email LIKE '%@demo.placement.example'
    AND (a.status <> 'OFFERED' OR p.joining_date < p.offer_date);
  IF bad > 0 THEN
    RAISE EXCEPTION '% demo placement(s) inconsistent; rolled back', bad;
  END IF;

  -- expected totals
  IF (SELECT count(*) FROM students WHERE email LIKE '%@demo.placement.example') <> 10
     OR (SELECT count(*) FROM companies WHERE name LIKE '% (Demo)') <> 5
     OR (SELECT count(*) FROM jobs WHERE description LIKE '[DEMO]%') <> 5 THEN
    RAISE EXCEPTION 'Unexpected demo totals (students/companies/jobs); rolled back';
  END IF;
END $$;

COMMIT;

-- Summary (read-only)
SELECT 'demo students' AS item, count(*) AS total FROM students WHERE email LIKE '%@demo.placement.example'
UNION ALL SELECT 'demo companies', count(*) FROM companies WHERE name LIKE '% (Demo)'
UNION ALL SELECT 'demo jobs', count(*) FROM jobs WHERE description LIKE '[DEMO]%'
UNION ALL SELECT 'demo applications', count(*) FROM applications a JOIN students s ON s.id = a.student_id WHERE s.email LIKE '%@demo.placement.example'
UNION ALL SELECT 'demo placements', count(*) FROM placements p JOIN applications a ON a.id = p.application_id JOIN students s ON s.id = a.student_id WHERE s.email LIKE '%@demo.placement.example'
UNION ALL SELECT 'demo notices', count(*) FROM notices WHERE title LIKE '[DEMO]%';
