CREATE TABLE users (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    full_name      VARCHAR(150) NOT NULL,
    email          VARCHAR(254) NULL,
    email_verified BOOLEAN      NOT NULL DEFAULT FALSE,
    phone          VARCHAR(20)  NULL,
    phone_verified BOOLEAN      NOT NULL DEFAULT FALSE,
    password_hash  VARCHAR(255) NULL,
    status         VARCHAR(30)  NOT NULL,
    created_at     DATETIME(6)  NOT NULL,
    updated_at     DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT uk_users_phone UNIQUE (phone)
);

CREATE TABLE roles (
    id   BIGINT      NOT NULL AUTO_INCREMENT,
    name VARCHAR(30) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_roles_name UNIQUE (name)
);

CREATE TABLE role_permissions (
    role_id    BIGINT      NOT NULL,
    permission VARCHAR(50) NOT NULL,
    PRIMARY KEY (role_id, permission),
    CONSTRAINT fk_role_permissions_role FOREIGN KEY (role_id) REFERENCES roles (id)
);

CREATE TABLE user_roles (
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles (id)
);

CREATE TABLE social_accounts (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    user_id          BIGINT       NOT NULL,
    provider         VARCHAR(20)  NOT NULL,
    provider_user_id VARCHAR(255) NOT NULL,
    created_at       DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_social_provider_user UNIQUE (provider, provider_user_id),
    CONSTRAINT uk_social_user_provider UNIQUE (user_id, provider),
    CONSTRAINT fk_social_accounts_user FOREIGN KEY (user_id) REFERENCES users (id)
);

-- Only a SHA-256 hash of each refresh token is stored.
CREATE TABLE refresh_tokens (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    user_id    BIGINT      NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    revoked_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_refresh_tokens_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users (id)
);

INSERT INTO roles (name) VALUES ('SUPER_ADMIN'), ('ADMIN'), ('TEACHER'), ('PARENT'), ('STUDENT');

-- SUPER_ADMIN always has every permission (enforced in code), so it needs no rows here.
-- TEACHER, PARENT and STUDENT get permissions as their features are added.
INSERT INTO role_permissions (role_id, permission) SELECT id, 'USER_READ' FROM roles WHERE name = 'ADMIN';
INSERT INTO role_permissions (role_id, permission) SELECT id, 'USER_CREATE' FROM roles WHERE name = 'ADMIN';
INSERT INTO role_permissions (role_id, permission) SELECT id, 'USER_UPDATE' FROM roles WHERE name = 'ADMIN';
INSERT INTO role_permissions (role_id, permission) SELECT id, 'USER_STATUS_UPDATE' FROM roles WHERE name = 'ADMIN';
INSERT INTO role_permissions (role_id, permission) SELECT id, 'USER_ROLE_ASSIGN' FROM roles WHERE name = 'ADMIN';
INSERT INTO role_permissions (role_id, permission) SELECT id, 'ROLE_READ' FROM roles WHERE name = 'ADMIN';
