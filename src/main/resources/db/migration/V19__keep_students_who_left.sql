-- A student who leaves a group keeps their row, with the time they left, on the clock of the database. Only rows without it count as in the group.
-- in_group is null after leaving, so the same student can come back to the group.
ALTER TABLE group_students ADD COLUMN left_at DATETIME(6) NULL;
ALTER TABLE group_students ADD COLUMN in_group BOOLEAN NULL DEFAULT TRUE;
-- The new keys come first, because the foreign key of the group needs an index at all times.
ALTER TABLE group_students ADD CONSTRAINT uk_group_students_user_in UNIQUE (group_id, user_id, in_group);
ALTER TABLE group_students ADD CONSTRAINT uk_group_students_child_in UNIQUE (group_id, child_id, in_group);
ALTER TABLE group_students DROP CONSTRAINT uk_group_students_user;
ALTER TABLE group_students DROP CONSTRAINT uk_group_students_child;
