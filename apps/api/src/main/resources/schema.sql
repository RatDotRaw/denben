-- Application schema. Spring Session manages its own SPRING_SESSION* tables.
CREATE TABLE IF NOT EXISTS users (
    id            BIGINT       NOT NULL,
    email         VARCHAR(255) NOT NULL,
    username      VARCHAR(255) NULL,
    password_hash VARCHAR(255) NOT NULL,
    role          VARCHAR(32)  NOT NULL DEFAULT 'USER',
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_DATE(),
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT uk_users_username UNIQUE (username)
);
