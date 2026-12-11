-- Supports monthly totals across an owner's accounts and categories for one financial direction.
CREATE INDEX ix_transactions_user_type_date
    ON transactions (user_id, type, transaction_date);
