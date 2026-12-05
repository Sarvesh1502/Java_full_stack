-- =====================================================================
-- 03_validate_demo_data.sql  —  READ-ONLY checks after seeding.
-- Every row in the "checks" result should say PASS.
-- Run:  psql "$DATABASE_URL" -f 03_validate_demo_data.sql
-- =====================================================================

WITH demo_students AS (
  SELECT * FROM students WHERE email LIKE '%@demo.placement.example'
), demo_apps AS (
  SELECT a.* FROM applications a JOIN demo_students s ON s.id = a.student_id
), demo_placements AS (
  SELECT p.* FROM placements p JOIN demo_apps a ON a.id = p.application_id
), checks AS (
  SELECT 1 AS n, 'exactly 10 demo students' AS check_name,
         (SELECT count(*) FROM demo_students) = 10 AS ok
  UNION ALL SELECT 2, 'exactly 5 demo companies',
         (SELECT count(*) FROM companies WHERE name LIKE '% (Demo)') = 5
  UNION ALL SELECT 3, 'exactly 5 demo jobs',
         (SELECT count(*) FROM jobs WHERE description LIKE '[DEMO]%') = 5
  UNION ALL SELECT 4, 'demo jobs all belong to demo companies',
         NOT EXISTS (SELECT 1 FROM jobs j JOIN companies c ON c.id = j.company_id
                     WHERE j.description LIKE '[DEMO]%' AND c.name NOT LIKE '% (Demo)')
  UNION ALL SELECT 5, '16 demo applications, all to demo jobs',
         (SELECT count(*) FROM demo_apps) = 16
         AND NOT EXISTS (SELECT 1 FROM demo_apps a JOIN jobs j ON j.id = a.job_id
                         WHERE j.description NOT LIKE '[DEMO]%')
  UNION ALL SELECT 6, 'no duplicate (student, job) applications anywhere',
         NOT EXISTS (SELECT student_id, job_id FROM applications GROUP BY 1, 2 HAVING count(*) > 1)
  UNION ALL SELECT 7, 'every demo application meets eligibility rules',
         NOT EXISTS (
           SELECT 1 FROM demo_apps a
           JOIN students s ON s.id = a.student_id JOIN jobs j ON j.id = a.job_id
           WHERE (j.min_cgpa IS NOT NULL AND (s.cgpa IS NULL OR s.cgpa < j.min_cgpa))
              OR (j.max_backlogs IS NOT NULL AND coalesce(s.backlogs, 0) > j.max_backlogs)
              OR (j.eligible_graduation_year IS NOT NULL AND s.graduation_year IS DISTINCT FROM j.eligible_graduation_year)
              OR (EXISTS (SELECT 1 FROM job_eligible_branches b WHERE b.job_id = j.id)
                  AND NOT EXISTS (SELECT 1 FROM job_eligible_branches b
                                  WHERE b.job_id = j.id AND upper(trim(b.branch)) = upper(trim(s.branch)))))
  UNION ALL SELECT 8, '3 demo placements, each on an OFFERED application',
         (SELECT count(*) FROM demo_placements) = 3
         AND NOT EXISTS (SELECT 1 FROM demo_placements p JOIN applications a ON a.id = p.application_id
                         WHERE a.status <> 'OFFERED')
  UNION ALL SELECT 9, 'every OFFERED demo application has a placement',
         NOT EXISTS (SELECT 1 FROM demo_apps a WHERE a.status = 'OFFERED'
                     AND NOT EXISTS (SELECT 1 FROM placements p WHERE p.application_id = a.id))
  UNION ALL SELECT 10, 'placement joining date >= offer date',
         NOT EXISTS (SELECT 1 FROM demo_placements WHERE joining_date < offer_date)
  UNION ALL SELECT 11, 'no orphan skills / branches',
         NOT EXISTS (SELECT 1 FROM student_skills k LEFT JOIN students s ON s.id = k.student_id WHERE s.id IS NULL)
         AND NOT EXISTS (SELECT 1 FROM job_eligible_branches b LEFT JOIN jobs j ON j.id = b.job_id WHERE j.id IS NULL)
         AND NOT EXISTS (SELECT 1 FROM job_required_skills r LEFT JOIN jobs j ON j.id = r.job_id WHERE j.id IS NULL)
  UNION ALL SELECT 12, 'at least one TPO account still exists',
         EXISTS (SELECT 1 FROM users WHERE role = 'TPO')
  UNION ALL SELECT 13, 'all stored passwords are BCrypt hashes (no plain text)',
         NOT EXISTS (SELECT 1 FROM users WHERE password !~ '^\$2[aby]\$[0-9]{2}\$')
  UNION ALL SELECT 14, '3 demo notices',
         (SELECT count(*) FROM notices WHERE title LIKE '[DEMO]%') = 3
)
SELECT n, check_name, CASE WHEN ok THEN 'PASS' ELSE 'FAIL' END AS result
FROM checks ORDER BY n;

-- Application status breakdown for demo data
SELECT a.status, count(*) AS applications
FROM applications a JOIN students s ON s.id = a.student_id
WHERE s.email LIKE '%@demo.placement.example'
GROUP BY a.status ORDER BY a.status;

-- Demo jobs overview
SELECT c.name AS company, j.title, j.ctc_lpa, j.application_deadline,
       CASE WHEN j.application_deadline < current_date THEN 'Closed' ELSE 'Open' END AS drive,
       (SELECT count(*) FROM applications a WHERE a.job_id = j.id) AS applications
FROM jobs j JOIN companies c ON c.id = j.company_id
WHERE j.description LIKE '[DEMO]%'
ORDER BY j.ctc_lpa DESC;

-- Whole-database totals (demo + real)
SELECT 'users' AS table_name, count(*) FROM users
UNION ALL SELECT 'students', count(*) FROM students
UNION ALL SELECT 'companies', count(*) FROM companies
UNION ALL SELECT 'jobs', count(*) FROM jobs
UNION ALL SELECT 'applications', count(*) FROM applications
UNION ALL SELECT 'placements', count(*) FROM placements
UNION ALL SELECT 'notices', count(*) FROM notices;
