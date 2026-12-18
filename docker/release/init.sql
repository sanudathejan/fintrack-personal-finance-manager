\set ON_ERROR_STOP on
\getenv app_password FINTRACK_APP_DB_PASSWORD
CREATE ROLE fintrack LOGIN PASSWORD :'app_password';
CREATE DATABASE fintrack OWNER fintrack;
REVOKE ALL ON DATABASE fintrack FROM PUBLIC;
