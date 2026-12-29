ALTER TABLE users ADD COLUMN about VARCHAR(1000) NULL;
ALTER TABLE users ADD COLUMN years_of_experience INT NULL;
ALTER TABLE users ADD COLUMN taking_new_students BOOLEAN NOT NULL DEFAULT TRUE;

CREATE TABLE teacher_grades (
    user_id BIGINT      NOT NULL,
    grade   VARCHAR(20) NOT NULL,
    PRIMARY KEY (user_id, grade),
    CONSTRAINT fk_teacher_grades_user FOREIGN KEY (user_id) REFERENCES users (id)
);
-- Prices are only for grades the teacher teaches, so those already priced are taught.
INSERT INTO teacher_grades (user_id, grade) SELECT DISTINCT user_id, grade FROM teacher_prices;

-- When an admin checked the file. Approving a teacher checks everything they sent.
ALTER TABLE teacher_files ADD COLUMN checked_at DATETIME(6) NULL;
UPDATE teacher_files SET checked_at = uploaded_at WHERE user_id IN (SELECT id FROM users WHERE status <> 'PENDING_APPROVAL');
