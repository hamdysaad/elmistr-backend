-- Learning centers, managed from the dashboard. A teacher can belong to many.
CREATE TABLE centers (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    name       VARCHAR(150) NOT NULL,
    address    VARCHAR(300) NULL,
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at DATETIME(6)  NOT NULL,
    updated_at DATETIME(6)  NOT NULL,
    PRIMARY KEY (id)
);
-- The keys also stop a center with teachers from being deleted.
CREATE TABLE teacher_centers (
    user_id   BIGINT NOT NULL,
    center_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, center_id),
    CONSTRAINT fk_teacher_centers_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_teacher_centers_center FOREIGN KEY (center_id) REFERENCES centers (id)
);

-- Teachers used to write the name and address themselves. The same text becomes one center.
INSERT INTO centers (name, address, created_at, updated_at)
SELECT DISTINCT name, address, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6) FROM teaching_places WHERE place = 'CENTER' AND name IS NOT NULL;
INSERT INTO teacher_centers (user_id, center_id)
SELECT p.user_id, MIN(c.id) FROM teaching_places p
JOIN centers c ON c.name = p.name AND COALESCE(c.address, '') = COALESCE(p.address, '')
WHERE p.place = 'CENTER' GROUP BY p.user_id;
UPDATE teaching_places SET address = NULL WHERE place = 'CENTER' AND name IS NOT NULL;
ALTER TABLE teaching_places DROP COLUMN name;

INSERT INTO role_permissions (role_id, permission) SELECT id, 'CENTER_MANAGE' FROM roles WHERE name = 'ADMIN';
