-- The companies that send one-time codes, managed in the dashboard.
CREATE TABLE code_providers (
    id             VARCHAR(36)   NOT NULL,
    name           VARCHAR(100)  NOT NULL,
    type           VARCHAR(30)   NOT NULL,
    settings       VARCHAR(6000) NOT NULL,
    -- Encrypted.
    secrets        VARCHAR(2000) NOT NULL,
    active         BOOLEAN       NOT NULL DEFAULT FALSE,
    last_sent_at   DATETIME(6)   NULL,
    last_failed_at DATETIME(6)   NULL,
    last_error     VARCHAR(300)  NULL,
    created_at     DATETIME(6)   NOT NULL,
    updated_at     DATETIME(6)   NOT NULL,
    created_by     VARCHAR(36)   NULL,
    updated_by     VARCHAR(36)   NULL,
    deleted_at     DATETIME(6)   NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_code_providers_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT fk_code_providers_updated_by FOREIGN KEY (updated_by) REFERENCES users (id)
);

-- The order in which the channels are tried.
CREATE TABLE code_channels (
    id         VARCHAR(36) NOT NULL,
    channel    VARCHAR(20) NOT NULL,
    sort_order INT         NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_code_channels_channel UNIQUE (channel)
);
INSERT INTO code_channels (id, channel, sort_order) VALUES
    ('01a2c500-0000-7000-8000-000000000001', 'WHATSAPP', 1),
    ('01a2c500-0000-7000-8000-000000000002', 'SMS', 2),
    ('01a2c500-0000-7000-8000-000000000003', 'EMAIL', 3);

-- A code that may have gone to an email address proves nothing about the phone number.
ALTER TABLE phone_codes ADD COLUMN emailed BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE password_resets ADD COLUMN emailed BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE password_resets ADD COLUMN email VARCHAR(254) NULL;
ALTER TABLE password_resets MODIFY COLUMN phone VARCHAR(20) NULL;

-- Admins only look. Whoever controls where codes go could sign in as a super admin, so changing is for super admins.
INSERT INTO role_permissions (role_id, permission) SELECT id, 'CODE_PROVIDER_READ' FROM roles WHERE name = 'ADMIN';
