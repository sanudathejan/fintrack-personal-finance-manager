CREATE TABLE accounts (
    id UUID NOT NULL,
    user_id UUID NOT NULL,
    name VARCHAR(100) NOT NULL,
    type VARCHAR(10) NOT NULL,
    opening_balance NUMERIC(19,2) NOT NULL DEFAULT 0.00,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_accounts PRIMARY KEY (id),
    CONSTRAINT fk_accounts_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT uq_accounts_user_id_id UNIQUE (user_id, id),
    CONSTRAINT ck_accounts_name_normalized CHECK (
        name <> '' AND name !~ '^[[:space:]]|[[:space:]]$'
    ),
    CONSTRAINT ck_accounts_type_allowed CHECK (type IN ('CASH', 'BANK', 'SAVINGS')),
    CONSTRAINT ck_accounts_opening_balance_not_nan CHECK (opening_balance <> 'NaN'::numeric)
);

CREATE UNIQUE INDEX uq_accounts_user_name_normalized ON accounts (user_id, lower(name));
