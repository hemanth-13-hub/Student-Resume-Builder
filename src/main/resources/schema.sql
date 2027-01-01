CREATE TABLE IF NOT EXISTS users (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email VARCHAR(254) NOT NULL CHECK (email <> '' AND email = btrim(email)),
    password_hash VARCHAR(255) NOT NULL CHECK (password_hash <> '')
);

CREATE UNIQUE INDEX IF NOT EXISTS users_email_unique ON users (upper(email));

CREATE TABLE IF NOT EXISTS score_history (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    target_role VARCHAR(150) NOT NULL,
    score INTEGER NOT NULL CHECK (score BETWEEN 0 AND 100),
    job_match INTEGER CHECK (job_match BETWEEN 0 AND 100),
    checked_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS scores_by_owner ON score_history(owner_id, id DESC);

ALTER TABLE users ADD COLUMN IF NOT EXISTS email_verified BOOLEAN NOT NULL DEFAULT FALSE;
CREATE TABLE IF NOT EXISTS account_codes (
    user_id BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    digest BYTEA UNIQUE NOT NULL,
    issued_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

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

-- Reviewer membership is managed by the project operator, never by registration.
CREATE TABLE IF NOT EXISTS gallery_reviewers (
    user_id BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE
);

-- The student's copy is the only source of public text. Withdrawal removes the decision too.
CREATE TABLE IF NOT EXISTS gallery_reviews (
    permission_id BIGINT PRIMARY KEY REFERENCES gallery_permissions(id) ON DELETE CASCADE,
    reviewer_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    published BOOLEAN NOT NULL,
    reviewed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
