-- Where each center is. Null only for centers added before this.
ALTER TABLE centers ADD COLUMN lat DOUBLE NULL;
ALTER TABLE centers ADD COLUMN lng DOUBLE NULL;

-- Images and videos. The files themselves are on disk, under app.files.dir.
CREATE TABLE center_media (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    center_id    BIGINT      NOT NULL,
    kind         VARCHAR(20) NOT NULL,
    storage_key  VARCHAR(36) NOT NULL,
    content_type VARCHAR(50) NOT NULL,
    size_bytes   BIGINT      NOT NULL,
    uploaded_at  DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_center_media_center FOREIGN KEY (center_id) REFERENCES centers (id) ON DELETE CASCADE
);

-- The teachers and centers a user learns with. teacher_centers is something else: where a teacher teaches.
CREATE TABLE user_teachers (
    user_id    BIGINT NOT NULL,
    teacher_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, teacher_id),
    CONSTRAINT fk_user_teachers_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_user_teachers_teacher FOREIGN KEY (teacher_id) REFERENCES users (id)
);
CREATE TABLE user_centers (
    user_id   BIGINT NOT NULL,
    center_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, center_id),
    CONSTRAINT fk_user_centers_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_user_centers_center FOREIGN KEY (center_id) REFERENCES centers (id)
);
CREATE TABLE child_teachers (
    child_id   BIGINT NOT NULL,
    teacher_id BIGINT NOT NULL,
    PRIMARY KEY (child_id, teacher_id),
    CONSTRAINT fk_child_teachers_child FOREIGN KEY (child_id) REFERENCES children (id),
    CONSTRAINT fk_child_teachers_teacher FOREIGN KEY (teacher_id) REFERENCES users (id)
);
CREATE TABLE child_centers (
    child_id  BIGINT NOT NULL,
    center_id BIGINT NOT NULL,
    PRIMARY KEY (child_id, center_id),
    CONSTRAINT fk_child_centers_child FOREIGN KEY (child_id) REFERENCES children (id),
    CONSTRAINT fk_child_centers_center FOREIGN KEY (center_id) REFERENCES centers (id)
);
