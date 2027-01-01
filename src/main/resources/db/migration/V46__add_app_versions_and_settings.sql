-- Which versions of the apps still work. An app without a row is never told to update.
CREATE TABLE app_versions (
    id              VARCHAR(36)  NOT NULL,
    app             VARCHAR(20)  NOT NULL,
    platform        VARCHAR(20)  NOT NULL,
    -- Anything older has to update, and anything older than the latest is asked to.
    minimum_version VARCHAR(30)  NOT NULL,
    latest_version  VARCHAR(30)  NOT NULL,
    store_url       VARCHAR(500) NULL,
    created_at   DATETIME(6)  NOT NULL,
    updated_at   DATETIME(6)  NOT NULL,
    created_by   VARCHAR(36)  NULL,
    updated_by   VARCHAR(36)  NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_app_versions UNIQUE (app, platform),
    CONSTRAINT fk_app_versions_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT fk_app_versions_updated_by FOREIGN KEY (updated_by) REFERENCES users (id)
);

-- Switches and short texts that admins change without a new version of anything. Never for passwords or keys.
CREATE TABLE app_settings (
    id            VARCHAR(36)  NOT NULL,
    name          VARCHAR(100) NOT NULL,
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    setting_value VARCHAR(500) NULL,
    description   VARCHAR(300) NULL,
    -- The apps get only these, and everyone can read them.
    for_apps      BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at   DATETIME(6)  NOT NULL,
    updated_at   DATETIME(6)  NOT NULL,
    created_by   VARCHAR(36)  NULL,
    updated_by   VARCHAR(36)  NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_app_settings_name UNIQUE (name),
    CONSTRAINT fk_app_settings_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT fk_app_settings_updated_by FOREIGN KEY (updated_by) REFERENCES users (id)
);

INSERT INTO role_permissions (role_id, permission) SELECT id, 'APP_CONFIG_READ' FROM roles WHERE name = 'ADMIN';
INSERT INTO role_permissions (role_id, permission) SELECT id, 'APP_CONFIG_UPDATE' FROM roles WHERE name = 'ADMIN';
