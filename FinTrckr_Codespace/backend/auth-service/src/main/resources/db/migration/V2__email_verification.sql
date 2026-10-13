-- Email verification.
--
-- Accounts that already exist were created before verification existed; they are treated as
-- verified (DEFAULT true while adding the column), otherwise every current user would be
-- locked out on upgrade. The default is then dropped so every NEW row must state its value
-- explicitly (the application always does: LOCAL accounts start false).
ALTER TABLE users ADD COLUMN IF NOT EXISTS email_verified boolean NOT NULL DEFAULT true;
ALTER TABLE users ALTER COLUMN email_verified DROP DEFAULT;

CREATE TABLE IF NOT EXISTS email_verification_tokens (
    id         varchar(255) NOT NULL,
    user_id    varchar(255) NOT NULL,
    token_hash varchar(64)  NOT NULL,
    expires_at timestamp(6) with time zone NOT NULL,
    used_at    timestamp(6) with time zone,
    created_at timestamp(6) with time zone NOT NULL,
    CONSTRAINT email_verification_tokens_pkey PRIMARY KEY (id),
    CONSTRAINT fk_evt_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_evt_token_hash ON email_verification_tokens (token_hash);
CREATE INDEX IF NOT EXISTS idx_evt_user ON email_verification_tokens (user_id);
