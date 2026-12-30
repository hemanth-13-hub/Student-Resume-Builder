CREATE TABLE IF NOT EXISTS users (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email VARCHAR(254) NOT NULL CHECK (email <> '' AND email = btrim(email)),
    password_hash VARCHAR(255) NOT NULL CHECK (password_hash <> '')
);

CREATE UNIQUE INDEX IF NOT EXISTS users_email_unique ON users (upper(email));
