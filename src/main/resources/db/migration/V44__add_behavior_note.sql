-- What the teacher says about the behavior of a student in a session. The parent sees it with the report, like the behavior.
ALTER TABLE session_students ADD COLUMN behavior_note VARCHAR(500) NULL;
