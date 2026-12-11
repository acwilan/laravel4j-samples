-- Account and token tables from the pinned Laravel4j identity schema.
CREATE TABLE laravel4j_users (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email text NOT NULL UNIQUE,
    password_hash text NOT NULL,
    session_version bigint NOT NULL DEFAULT 0,
    email_verified_at timestamptz
);

CREATE TABLE laravel4j_api_tokens (
    id uuid PRIMARY KEY,
    user_id bigint NOT NULL REFERENCES laravel4j_users (id) ON DELETE CASCADE,
    digest bytea NOT NULL UNIQUE,
    scopes text[] NOT NULL CHECK (cardinality(scopes) > 0)
);

CREATE INDEX laravel4j_api_tokens_user_id_idx ON laravel4j_api_tokens (user_id);

INSERT INTO laravel4j_users (email, password_hash) VALUES ('demo@example.test', 'disabled');
