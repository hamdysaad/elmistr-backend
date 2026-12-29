-- Deleting one of these only sets the time it was deleted. The row stays, with everything that refers to it.
ALTER TABLE children ADD COLUMN deleted_at DATETIME(6) NULL;
ALTER TABLE teaching_sessions ADD COLUMN deleted_at DATETIME(6) NULL;
ALTER TABLE teaching_groups ADD COLUMN deleted_at DATETIME(6) NULL;
ALTER TABLE centers ADD COLUMN deleted_at DATETIME(6) NULL;
ALTER TABLE grades ADD COLUMN deleted_at DATETIME(6) NULL;
ALTER TABLE subjects ADD COLUMN deleted_at DATETIME(6) NULL;
