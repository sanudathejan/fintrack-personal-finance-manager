CREATE TABLE transactions (
    id UUID NOT NULL,
    user_id UUID NOT NULL,
    account_id UUID NOT NULL,
    category_id UUID NOT NULL,
    type VARCHAR(10) NOT NULL,
    amount NUMERIC(19,2) NOT NULL,
    description VARCHAR(500),
    transaction_date DATE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_transactions PRIMARY KEY (id),
    CONSTRAINT fk_transactions_user FOREIGN KEY (user_id)
        REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_transactions_account_owner FOREIGN KEY (user_id, account_id)
        REFERENCES accounts (user_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_transactions_category_owner_type FOREIGN KEY (user_id, category_id, type)
        REFERENCES categories (user_id, id, type) ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT ck_transactions_type_allowed CHECK (type IN ('INCOME', 'EXPENSE')),
    CONSTRAINT ck_transactions_amount_positive CHECK (amount > 0 AND amount <> 'NaN'::numeric),
    CONSTRAINT ck_transactions_description_normalized CHECK (
        description <> '' AND description !~ '^[[:space:]]|[[:space:]]$'
    )
);

CREATE INDEX ix_transactions_user_date_id ON transactions (user_id, transaction_date DESC, id DESC);
CREATE INDEX ix_transactions_user_account_date ON transactions (user_id, account_id, transaction_date);
CREATE INDEX ix_transactions_user_category_type_date ON transactions (user_id, category_id, type, transaction_date);
