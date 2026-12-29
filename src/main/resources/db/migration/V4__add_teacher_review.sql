-- When a pending teacher sent their photo and ID to be checked. Null until then.
ALTER TABLE users ADD COLUMN review_requested_at DATETIME(6) NULL;

CREATE TABLE teacher_places (
    user_id BIGINT      NOT NULL,
    place   VARCHAR(20) NOT NULL,
    PRIMARY KEY (user_id, place),
    CONSTRAINT fk_teacher_places_user FOREIGN KEY (user_id) REFERENCES users (id)
);

-- The files themselves are on disk, under app.files.dir.
CREATE TABLE teacher_files (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    user_id      BIGINT      NOT NULL,
    kind         VARCHAR(20) NOT NULL,
    storage_key  VARCHAR(36) NOT NULL,
    content_type VARCHAR(50) NOT NULL,
    size_bytes   BIGINT      NOT NULL,
    uploaded_at  DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_teacher_files_user FOREIGN KEY (user_id) REFERENCES users (id)
);
