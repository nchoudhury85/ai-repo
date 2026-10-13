-- Baseline of the Hibernate-generated schema; idempotent so it also baselines an existing dev DB.

CREATE TABLE IF NOT EXISTS user_profiles (
    id            varchar(255) NOT NULL,
    email         varchar(255) NOT NULL,
    name          varchar(255),
    registered_at timestamp(6) with time zone NOT NULL,
    CONSTRAINT user_profiles_pkey PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS transactions (
    id                    varchar(255) NOT NULL,
    source_transaction_id varchar(255) NOT NULL,
    user_id               varchar(255) NOT NULL,
    amount                numeric(19,2) NOT NULL,
    occurred_at           timestamp(6) with time zone NOT NULL,
    CONSTRAINT transactions_pkey PRIMARY KEY (id),
    CONSTRAINT uk_transactions_source UNIQUE (source_transaction_id)
);

CREATE INDEX IF NOT EXISTS idx_transactions_user_occurred ON transactions (user_id, occurred_at);
CREATE INDEX IF NOT EXISTS idx_transactions_occurred ON transactions (occurred_at);
