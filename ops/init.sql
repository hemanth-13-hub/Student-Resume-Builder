-- Executed once on a new production volume. Only the administrator creates databases.
\getenv app_password APP_PASSWORD
CREATE ROLE resume_app LOGIN PASSWORD :'app_password' NOSUPERUSER NOCREATEDB NOCREATEROLE;
REVOKE ALL ON DATABASE student_resume_builder FROM PUBLIC;
GRANT CONNECT ON DATABASE student_resume_builder TO resume_app;
GRANT USAGE, CREATE ON SCHEMA public TO resume_app;
