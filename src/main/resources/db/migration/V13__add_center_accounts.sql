-- People who sign in for a center, to see its teachers and students. A center can have several.
INSERT INTO roles (name) VALUES ('CENTER');

ALTER TABLE users ADD COLUMN managed_center_id BIGINT NULL;
ALTER TABLE users ADD CONSTRAINT fk_users_managed_center FOREIGN KEY (managed_center_id) REFERENCES centers (id);
