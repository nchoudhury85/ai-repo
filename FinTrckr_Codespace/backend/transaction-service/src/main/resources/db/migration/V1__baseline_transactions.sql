-- Baseline of the Hibernate-generated schema; idempotent so it also baselines an existing dev DB.

CREATE TABLE IF NOT EXISTS incomes (
    id          varchar(255) NOT NULL,
    user_id     varchar(255) NOT NULL,
    amount      numeric(19,2) NOT NULL,
    occurred_on date NOT NULL,
    source      varchar(100) NOT NULL,
    category    varchar(50)  NOT NULL,
    created_at  timestamp(6) with time zone NOT NULL,
    updated_at  timestamp(6) with time zone NOT NULL,
    CONSTRAINT incomes_pkey PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_incomes_user_date ON incomes (user_id, occurred_on);

CREATE TABLE IF NOT EXISTS expenses (
    id          varchar(255) NOT NULL,
    user_id     varchar(255) NOT NULL,
    amount      numeric(19,2) NOT NULL,
    occurred_on date NOT NULL,
    merchant    varchar(100) NOT NULL,
    category    varchar(50)  NOT NULL,
    created_at  timestamp(6) with time zone NOT NULL,
    updated_at  timestamp(6) with time zone NOT NULL,
    CONSTRAINT expenses_pkey PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_expenses_user_date ON expenses (user_id, occurred_on);
CREATE INDEX IF NOT EXISTS idx_expenses_user_category ON expenses (user_id, category);

CREATE TABLE IF NOT EXISTS budget_limits (
    id            varchar(255) NOT NULL,
    user_id       varchar(255) NOT NULL,
    category      varchar(50)  NOT NULL,
    monthly_limit numeric(19,2) NOT NULL,
    CONSTRAINT budget_limits_pkey PRIMARY KEY (id),
    CONSTRAINT uk_budget_user_category UNIQUE (user_id, category)
);
