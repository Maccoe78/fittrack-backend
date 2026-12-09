#!/bin/sh

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<'EOSQL'
\getenv test_db_password TEST_DB_PASSWORD
CREATE USER test_user WITH PASSWORD :'test_db_password';
EOSQL