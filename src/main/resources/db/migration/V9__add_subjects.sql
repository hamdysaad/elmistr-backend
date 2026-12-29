-- School subjects, managed from the dashboard like grades. The code never changes.
CREATE TABLE subjects (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    code       VARCHAR(30)  NOT NULL,
    name_en    VARCHAR(50)  NOT NULL,
    name_ar    VARCHAR(50)  NOT NULL,
    sort_order INT          NOT NULL,
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at DATETIME(6)  NOT NULL,
    updated_at DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_subjects_code UNIQUE (code)
);
INSERT INTO subjects (code, name_en, name_ar, sort_order, created_at, updated_at) VALUES
    ('MATH', 'Mathematics', 'رياضيات', 10, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6)),
    ('ARABIC', 'Arabic', 'لغة عربية', 20, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6)),
    ('ENGLISH', 'English', 'لغة إنجليزية', 30, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6)),
    ('SCIENCE', 'Science', 'علوم', 40, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6)),
    ('PHYSICS', 'Physics', 'فيزياء', 50, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6)),
    ('CHEMISTRY', 'Chemistry', 'كيمياء', 60, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6)),
    ('SOCIAL_STUDIES', 'Social studies', 'دراسات اجتماعية', 70, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6)),
    ('FRENCH', 'French', 'لغة فرنسية', 80, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6)),
    ('OTHER', 'Other', 'مادة أخرى', 90, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6));

-- This also stops a subject that is in use from being deleted.
ALTER TABLE teacher_subjects ADD CONSTRAINT fk_teacher_subjects_subject FOREIGN KEY (subject) REFERENCES subjects (code);

INSERT INTO role_permissions (role_id, permission) SELECT id, 'SUBJECT_MANAGE' FROM roles WHERE name = 'ADMIN';
