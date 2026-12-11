CREATE TABLE savings_goals (
    id UUID NOT NULL,
    user_id UUID NOT NULL,
    name VARCHAR(120) NOT NULL,
    target_amount NUMERIC(19,2) NOT NULL,
    deadline DATE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_savings_goals PRIMARY KEY (id),
    CONSTRAINT fk_savings_goals_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT ck_savings_goals_name_normalized CHECK (
        name <> '' AND name !~ '^[[:space:]]|[[:space:]]$'
    ),
    CONSTRAINT ck_savings_goals_target_amount_positive CHECK (
        target_amount > 0 AND target_amount <> 'NaN'::numeric
    )
);

CREATE INDEX ix_savings_goals_user_created_id ON savings_goals (user_id, created_at DESC, id DESC);
