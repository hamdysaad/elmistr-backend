-- School grades, managed from the dashboard. Other tables refer to the code, which never changes.
CREATE TABLE grades (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    code       VARCHAR(20)  NOT NULL,
    name_en    VARCHAR(50)  NOT NULL,
    name_ar    VARCHAR(50)  NOT NULL,
    sort_order INT          NOT NULL,
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at DATETIME(6)  NOT NULL,
    updated_at DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_grades_code UNIQUE (code)
);
INSERT INTO grades (code, name_en, name_ar, sort_order, created_at, updated_at) VALUES
    ('PRIMARY_4', 'Primary 4', '٤ ابتدائي', 40, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6)),
    ('PRIMARY_5', 'Primary 5', '٥ ابتدائي', 50, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6)),
    ('PRIMARY_6', 'Primary 6', '٦ ابتدائي', 60, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6)),
    ('PREP_1', 'Prep 1', '١ إعدادي', 70, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6)),
    ('PREP_2', 'Prep 2', '٢ إعدادي', 80, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6)),
    ('PREP_3', 'Prep 3', '٣ إعدادي', 90, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6)),
    ('SEC_1', 'Sec 1', '١ ثانوي', 100, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6)),
    ('SEC_2', 'Sec 2', '٢ ثانوي', 110, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6)),
    ('SEC_3', 'Sec 3', '٣ ثانوي', 120, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6));

-- These also stop a grade that is in use from being deleted.
ALTER TABLE children ADD CONSTRAINT fk_children_grade FOREIGN KEY (grade) REFERENCES grades (code);
ALTER TABLE teacher_grades ADD CONSTRAINT fk_teacher_grades_grade FOREIGN KEY (grade) REFERENCES grades (code);
ALTER TABLE teacher_prices ADD CONSTRAINT fk_teacher_prices_grade FOREIGN KEY (grade) REFERENCES grades (code);

INSERT INTO role_permissions (role_id, permission) SELECT id, 'GRADE_MANAGE' FROM roles WHERE name = 'ADMIN';
