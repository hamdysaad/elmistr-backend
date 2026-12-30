-- What a teacher does inside a session besides attendance: a quiz out of 10, behavior and a report to the parents.
ALTER TABLE group_sessions ADD COLUMN quiz_title VARCHAR(100) NULL;
ALTER TABLE group_sessions ADD COLUMN topic VARCHAR(200) NULL;
ALTER TABLE group_sessions ADD COLUMN homework VARCHAR(500) NULL;
ALTER TABLE group_sessions ADD COLUMN homework_due DATE NULL;
-- Parents see the marks, behavior and report once it is set.
ALTER TABLE group_sessions ADD COLUMN report_sent_at DATETIME(6) NULL;
ALTER TABLE session_students ADD COLUMN mark INT NULL;
ALTER TABLE session_students ADD COLUMN behavior VARCHAR(20) NULL;
ALTER TABLE session_students ADD COLUMN parent_note VARCHAR(500) NULL;
