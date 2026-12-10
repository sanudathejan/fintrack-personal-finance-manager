CREATE TABLE budgets (
    id UUID NOT NULL,
    user_id UUID NOT NULL,
    category_id UUID NOT NULL,
    category_type VARCHAR(10) NOT NULL DEFAULT 'EXPENSE',
    amount NUMERIC(19,2) NOT NULL,
    month DATE NOT NULL,

    CONSTRAINT pk_budgets PRIMARY KEY (id),
    CONSTRAINT fk_budgets_category_owner_type FOREIGN KEY (user_id, category_id, category_type)
        REFERENCES categories (user_id, id, type) ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT ck_budgets_category_type_expense CHECK (category_type = 'EXPENSE'),
    CONSTRAINT ck_budgets_amount_positive CHECK (amount > 0 AND amount <> 'NaN'::numeric),
    CONSTRAINT ck_budgets_month_start CHECK (isfinite(month) AND EXTRACT(DAY FROM month) = 1),
    CONSTRAINT uq_budgets_user_category_month UNIQUE (user_id, category_id, month)
);

CREATE INDEX ix_budgets_user_month ON budgets (user_id, month);
