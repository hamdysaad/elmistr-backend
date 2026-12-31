-- For a teacher's own home, and for where they set out from to the homes of students. A center has its own location.
ALTER TABLE teaching_places ADD COLUMN lat DOUBLE NULL;
ALTER TABLE teaching_places ADD COLUMN lng DOUBLE NULL;
