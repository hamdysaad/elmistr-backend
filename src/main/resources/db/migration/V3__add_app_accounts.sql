-- The apps show first and last names separately. Existing names are split at the first space.
ALTER TABLE users ADD COLUMN first_name VARCHAR(150) NOT NULL DEFAULT '';
ALTER TABLE users ADD COLUMN last_name VARCHAR(150) NOT NULL DEFAULT '';
UPDATE users SET
    first_name = CASE WHEN LOCATE(' ', full_name) = 0 THEN full_name ELSE SUBSTRING(full_name, 1, LOCATE(' ', full_name) - 1) END,
    last_name = CASE WHEN LOCATE(' ', full_name) = 0 THEN '' ELSE TRIM(SUBSTRING(full_name, LOCATE(' ', full_name) + 1)) END;
ALTER TABLE users DROP COLUMN full_name;

ALTER TABLE users ADD COLUMN relation VARCHAR(20) NULL;
ALTER TABLE users ADD COLUMN terms_accepted_at DATETIME(6) NULL;
ALTER TABLE users ADD COLUMN password_changed_at DATETIME(6) NULL;

CREATE TABLE teacher_subjects (
    user_id BIGINT      NOT NULL,
    subject VARCHAR(30) NOT NULL,
    PRIMARY KEY (user_id, subject),
    CONSTRAINT fk_teacher_subjects_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE children (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    parent_id   BIGINT       NOT NULL,
    first_name  VARCHAR(75)  NOT NULL,
    last_name   VARCHAR(75)  NOT NULL,
    grade       VARCHAR(20)  NOT NULL,
    school_type VARCHAR(20)  NOT NULL,
    school      VARCHAR(150) NULL,
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_children_parent FOREIGN KEY (parent_id) REFERENCES users (id)
);

-- Codes that prove someone holds a phone number. Only a keyed hash of each code is stored.
CREATE TABLE phone_codes (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    phone      VARCHAR(20) NOT NULL,
    purpose    VARCHAR(20) NOT NULL,
    code_hash  VARCHAR(64) NOT NULL,
    attempts   INT         NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    used_at    DATETIME(6) NULL,
    PRIMARY KEY (id)
);
CREATE INDEX ix_phone_codes_phone_created ON phone_codes (phone, created_at);

-- A session is one signed-in device. It keeps its id while its refresh tokens are replaced.
ALTER TABLE refresh_tokens ADD COLUMN session_id VARCHAR(36) NOT NULL DEFAULT '';
ALTER TABLE refresh_tokens ADD COLUMN device_name VARCHAR(100) NULL;
ALTER TABLE refresh_tokens ADD COLUMN signed_in_at DATETIME(6) NULL;
UPDATE refresh_tokens SET session_id = CAST(id AS CHAR(36)), signed_in_at = created_at;
CREATE INDEX ix_refresh_tokens_session ON refresh_tokens (user_id, session_id);
