-- A season belongs to a teacher or to a center. Each group says who teaches it, because those of a center have several teachers.
ALTER TABLE teaching_groups ADD COLUMN teacher_id VARCHAR(36) NULL;
UPDATE teaching_groups SET teacher_id = (SELECT s.teacher_id FROM seasons s WHERE s.id = teaching_groups.season_id);
ALTER TABLE teaching_groups MODIFY COLUMN teacher_id VARCHAR(36) NOT NULL;
ALTER TABLE teaching_groups ADD CONSTRAINT fk_teaching_groups_teacher FOREIGN KEY (teacher_id) REFERENCES users (id);
ALTER TABLE seasons MODIFY COLUMN teacher_id VARCHAR(36) NULL;
ALTER TABLE seasons ADD COLUMN center_id VARCHAR(36) NULL;
ALTER TABLE seasons ADD CONSTRAINT fk_seasons_center FOREIGN KEY (center_id) REFERENCES centers (id);
ALTER TABLE seasons ADD CONSTRAINT ck_seasons_owner CHECK ((teacher_id IS NULL AND center_id IS NOT NULL) OR (teacher_id IS NOT NULL AND center_id IS NULL));
