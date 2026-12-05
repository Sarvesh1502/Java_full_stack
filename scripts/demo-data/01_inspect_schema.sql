-- =====================================================================
-- 01_inspect_schema.sql  —  READ-ONLY. Changes nothing.
-- Campus Placement Portal: shows the real tables, columns, constraints
-- and current row counts, so the seed can be checked against the live DB.
-- Run:  psql "$DATABASE_URL" -f 01_inspect_schema.sql
-- =====================================================================

\echo '--- Tables in schema public ---'
SELECT table_name
FROM information_schema.tables
WHERE table_schema = 'public' AND table_type = 'BASE TABLE'
ORDER BY table_name;

\echo '--- Columns used by the demo seed ---'
SELECT table_name, column_name, data_type, is_nullable
FROM information_schema.columns
WHERE table_schema = 'public'
  AND table_name IN ('users','students','student_skills','companies','jobs',
                     'job_eligible_branches','job_required_skills',
                     'applications','placements','notices')
ORDER BY table_name, ordinal_position;

\echo '--- Unique / primary-key / foreign-key / check constraints ---'
SELECT tc.table_name, tc.constraint_type, tc.constraint_name,
       string_agg(kcu.column_name, ', ' ORDER BY kcu.ordinal_position) AS columns
FROM information_schema.table_constraints tc
LEFT JOIN information_schema.key_column_usage kcu
       ON kcu.constraint_name = tc.constraint_name AND kcu.table_schema = tc.table_schema
WHERE tc.table_schema = 'public'
  AND tc.table_name IN ('users','students','student_skills','companies','jobs',
                        'job_eligible_branches','job_required_skills',
                        'applications','placements','notices')
GROUP BY tc.table_name, tc.constraint_type, tc.constraint_name
ORDER BY tc.table_name, tc.constraint_type;

\echo '--- Allowed application statuses (check constraint) ---'
SELECT conname, pg_get_constraintdef(oid) AS definition
FROM pg_constraint
WHERE conrelid = 'public.applications'::regclass AND contype = 'c';

\echo '--- Current row counts (no personal data shown) ---'
SELECT 'users' AS table_name, count(*) FROM users
UNION ALL SELECT 'users (TPO)', count(*) FROM users WHERE role = 'TPO'
UNION ALL SELECT 'students', count(*) FROM students
UNION ALL SELECT 'companies', count(*) FROM companies
UNION ALL SELECT 'jobs', count(*) FROM jobs
UNION ALL SELECT 'applications', count(*) FROM applications
UNION ALL SELECT 'placements', count(*) FROM placements
UNION ALL SELECT 'notices', count(*) FROM notices;
