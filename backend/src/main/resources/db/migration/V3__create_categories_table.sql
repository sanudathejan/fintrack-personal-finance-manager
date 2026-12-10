CREATE TABLE categories (
    id UUID NOT NULL,
    user_id UUID NOT NULL,
    name VARCHAR(80) NOT NULL,
    type VARCHAR(10) NOT NULL,
    color CHAR(7),
    icon VARCHAR(60),

    CONSTRAINT pk_categories PRIMARY KEY (id),
    CONSTRAINT fk_categories_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT uq_categories_user_id_id UNIQUE (user_id, id),
    CONSTRAINT uq_categories_user_id_id_type UNIQUE (user_id, id, type),
    CONSTRAINT ck_categories_name_normalized CHECK (
        name <> '' AND name !~ '^[[:space:]]|[[:space:]]$'
    ),
    CONSTRAINT ck_categories_type_allowed CHECK (type IN ('INCOME', 'EXPENSE')),
    CONSTRAINT ck_categories_color_format CHECK (color COLLATE "C" ~ '^#[0-9A-F]{6}$'),
    CONSTRAINT ck_categories_icon_format CHECK (icon COLLATE "C" ~ '^[a-z0-9]+(-[a-z0-9]+)*$')
);

CREATE UNIQUE INDEX uq_categories_user_type_name_normalized ON categories (user_id, type, lower(name));
