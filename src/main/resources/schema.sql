CREATE TABLE IF NOT EXISTS users (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email VARCHAR(254) NOT NULL CHECK (email <> '' AND email = btrim(email)),
    password_hash VARCHAR(255) NOT NULL CHECK (password_hash <> '')
);

CREATE UNIQUE INDEX IF NOT EXISTS users_email_unique ON users (upper(email));

CREATE TABLE IF NOT EXISTS resume_drafts (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title VARCHAR(100) NOT NULL,
    layout VARCHAR(20) NOT NULL,
    content JSONB NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS resume_drafts_by_owner ON resume_drafts (owner_id, updated_at DESC);

CREATE TABLE IF NOT EXISTS github_links (
    owner_id BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    github_id BIGINT NOT NULL,
    login TEXT NOT NULL
);

-- A pending permission covers only the text the student explicitly approved.
CREATE TABLE IF NOT EXISTS gallery_permissions (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    approved_copy TEXT NOT NULL CHECK (char_length(approved_copy) BETWEEN 1 AND 20000),
    granted_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS gallery_permissions_by_owner ON gallery_permissions (owner_id);
