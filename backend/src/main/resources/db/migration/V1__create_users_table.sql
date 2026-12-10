CREATE TABLE users (
    id UUID NOT NULL,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(254) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'LKR',
    theme VARCHAR(10) NOT NULL DEFAULT 'SYSTEM',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT ck_users_full_name_not_blank CHECK (full_name ~ '[^[:space:]]'),
    CONSTRAINT ck_users_email_normalized CHECK (
        email <> '' AND email !~ '^[[:space:]]|[[:space:]]$' AND email = lower(email)
    ),
    CONSTRAINT ck_users_password_hash_not_blank CHECK (password_hash ~ '[^[:space:]]'),
    CONSTRAINT ck_users_currency_format CHECK (currency COLLATE "C" ~ '^[A-Z]{3}$'),
    CONSTRAINT ck_users_theme_allowed CHECK (theme IN ('LIGHT', 'DARK', 'SYSTEM'))
);
