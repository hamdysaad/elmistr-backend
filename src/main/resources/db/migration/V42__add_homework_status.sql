-- Whether each student did the homework they had for the session, with a note. The old app had both, so its data keeps them.
ALTER TABLE session_students ADD COLUMN homework_status VARCHAR(20) NULL;
ALTER TABLE session_students ADD COLUMN homework_note VARCHAR(500) NULL;
