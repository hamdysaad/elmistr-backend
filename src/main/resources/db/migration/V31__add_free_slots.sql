-- A slot belongs to a season. A teacher adds it first, and it is free until a group takes it.
ALTER TABLE group_slots ADD COLUMN season_id VARCHAR(36) NULL;
UPDATE group_slots SET season_id = (SELECT g.season_id FROM teaching_groups g WHERE g.id = group_slots.group_id);
ALTER TABLE group_slots MODIFY COLUMN season_id VARCHAR(36) NOT NULL;
ALTER TABLE group_slots ADD CONSTRAINT fk_group_slots_season FOREIGN KEY (season_id) REFERENCES seasons (id);
ALTER TABLE group_slots MODIFY COLUMN group_id VARCHAR(36) NULL;
ALTER TABLE group_slots ADD COLUMN deleted_at DATETIME(6) NULL;
