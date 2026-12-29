-- A teacher's sessions, such as a school year, each with groups of students who come at the same times.
CREATE TABLE teaching_sessions (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    teacher_id BIGINT      NOT NULL,
    start_date DATE        NOT NULL,
    end_date   DATE        NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    created_by BIGINT      NULL,
    updated_by BIGINT      NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_teaching_sessions_teacher FOREIGN KEY (teacher_id) REFERENCES users (id),
    CONSTRAINT fk_teaching_sessions_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT fk_teaching_sessions_updated_by FOREIGN KEY (updated_by) REFERENCES users (id)
);
CREATE TABLE teaching_groups (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    session_id BIGINT       NOT NULL,
    name       VARCHAR(100) NOT NULL,
    grade      VARCHAR(20)  NOT NULL,
    place      VARCHAR(20)  NOT NULL,
    center_id  BIGINT       NULL,
    seats      INT          NOT NULL,
    created_at DATETIME(6)  NOT NULL,
    updated_at DATETIME(6)  NOT NULL,
    created_by BIGINT       NULL,
    updated_by BIGINT       NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_teaching_groups_session FOREIGN KEY (session_id) REFERENCES teaching_sessions (id),
    CONSTRAINT fk_teaching_groups_grade FOREIGN KEY (grade) REFERENCES grades (code),
    CONSTRAINT fk_teaching_groups_center FOREIGN KEY (center_id) REFERENCES centers (id),
    CONSTRAINT fk_teaching_groups_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT fk_teaching_groups_updated_by FOREIGN KEY (updated_by) REFERENCES users (id)
);
-- When a group meets: every week, or once when only_on is set. The time is in minutes after midnight in Egypt,
-- because a TIME column would be moved to another time zone on the way in and out.
CREATE TABLE group_slots (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    group_id     BIGINT      NOT NULL,
    weekday      VARCHAR(10) NOT NULL,
    only_on      DATE        NULL,
    start_minute INT         NOT NULL,
    minutes      INT         NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_group_slots_group FOREIGN KEY (group_id) REFERENCES teaching_groups (id)
);
-- Either a user or a child. Removing a child also ends what they joined.
CREATE TABLE group_students (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    group_id     BIGINT      NOT NULL,
    user_id      BIGINT      NULL,
    child_id     BIGINT      NULL,
    pays_for     VARCHAR(20) NOT NULL,
    paid_in_cash BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at   DATETIME(6) NOT NULL,
    updated_at   DATETIME(6) NOT NULL,
    created_by   BIGINT      NULL,
    updated_by   BIGINT      NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_group_students_user UNIQUE (group_id, user_id),
    CONSTRAINT uk_group_students_child UNIQUE (group_id, child_id),
    CONSTRAINT fk_group_students_group FOREIGN KEY (group_id) REFERENCES teaching_groups (id),
    CONSTRAINT fk_group_students_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_group_students_child FOREIGN KEY (child_id) REFERENCES children (id) ON DELETE CASCADE,
    CONSTRAINT fk_group_students_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT fk_group_students_updated_by FOREIGN KEY (updated_by) REFERENCES users (id)
);

-- Set while an account exists only because a teacher added a student with this phone number. Its owner takes it
-- over by signing up, and until then nobody can sign in to it.
ALTER TABLE users ADD COLUMN invited_at DATETIME(6) NULL;
-- A teacher who adds a student does not know the type of school.
ALTER TABLE children MODIFY COLUMN school_type VARCHAR(20) NULL;

INSERT INTO role_permissions (role_id, permission) SELECT id, 'MY_SESSIONS_READ' FROM roles WHERE name = 'TEACHER';
INSERT INTO role_permissions (role_id, permission) SELECT id, 'MY_SESSIONS_UPDATE' FROM roles WHERE name = 'TEACHER';
