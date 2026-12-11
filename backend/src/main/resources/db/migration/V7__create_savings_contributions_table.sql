CREATE TABLE savings_contributions (
    id UUID NOT NULL,
    goal_id UUID NOT NULL,
    amount NUMERIC(19,2) NOT NULL,
    contribution_date DATE NOT NULL,

    CONSTRAINT pk_savings_contributions PRIMARY KEY (id),
    CONSTRAINT fk_savings_contributions_goal FOREIGN KEY (goal_id)
        REFERENCES savings_goals (id) ON DELETE RESTRICT,
    CONSTRAINT ck_savings_contributions_amount_positive CHECK (amount > 0 AND amount <> 'NaN'::numeric)
);

CREATE INDEX ix_savings_contributions_goal_date_id
    ON savings_contributions (goal_id, contribution_date DESC, id DESC);
