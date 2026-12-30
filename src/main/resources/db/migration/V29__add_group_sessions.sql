-- One lesson of a group, which the teacher starts and ends. The time is that of the slot on that day, in minutes after
-- midnight in Egypt, because the slots of a group can change later.
CREATE TABLE group_sessions (
    id           VARCHAR(36) NOT NULL,
    group_id     VARCHAR(36) NOT NULL,
    session_date DATE        NOT NULL,
    start_minute INT         NOT NULL,
    minutes      INT         NOT NULL,
    started_at   DATETIME(6) NOT NULL,
    ended_at     DATETIME(6) NULL,
    created_at   DATETIME(6) NOT NULL,
    updated_at   DATETIME(6) NOT NULL,
    created_by   VARCHAR(36) NULL,
    updated_by   VARCHAR(36) NULL,
    deleted_at   DATETIME(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_group_sessions_group FOREIGN KEY (group_id) REFERENCES teaching_groups (id),
    CONSTRAINT fk_group_sessions_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT fk_group_sessions_updated_by FOREIGN KEY (updated_by) REFERENCES users (id)
);
CREATE INDEX ix_group_sessions_date ON group_sessions (group_id, session_date);
-- Who was expected and whether they came. The name and the price are those of that day.
CREATE TABLE session_students (
    id                VARCHAR(36)  NOT NULL,
    session_id        VARCHAR(36)  NOT NULL,
    user_id           VARCHAR(36)  NULL,
    child_id          VARCHAR(36)  NULL,
    full_name         VARCHAR(151) NOT NULL,
    pays_for          VARCHAR(20)  NOT NULL,
    price_per_session INT          NULL,
    attendance        VARCHAR(20)  NULL,
    note              VARCHAR(500) NULL,
    created_at        DATETIME(6)  NOT NULL,
    updated_at        DATETIME(6)  NOT NULL,
    created_by        VARCHAR(36)  NULL,
    updated_by        VARCHAR(36)  NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_session_students_user UNIQUE (session_id, user_id),
    CONSTRAINT uk_session_students_child UNIQUE (session_id, child_id),
    CONSTRAINT fk_session_students_session FOREIGN KEY (session_id) REFERENCES group_sessions (id),
    CONSTRAINT fk_session_students_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_session_students_child FOREIGN KEY (child_id) REFERENCES children (id),
    CONSTRAINT fk_session_students_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT fk_session_students_updated_by FOREIGN KEY (updated_by) REFERENCES users (id)
);
INSERT INTO role_permissions (role_id, permission) SELECT id, 'MY_SESSIONS_READ' FROM roles WHERE name = 'TEACHER';
INSERT INTO role_permissions (role_id, permission) SELECT id, 'MY_SESSIONS_UPDATE' FROM roles WHERE name = 'TEACHER';
