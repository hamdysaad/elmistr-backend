-- Every change to a user, child or center: who made it, when, and what it was before and after.
-- There is no foreign key to the record, because the log stays when a child or center is deleted.
CREATE TABLE audit_log (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    kind        VARCHAR(20) NOT NULL,
    record_id   BIGINT      NOT NULL,
    action      VARCHAR(20) NOT NULL,
    actor_id    BIGINT      NULL,
    happened_at DATETIME(6) NOT NULL,
    changes     MEDIUMTEXT  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_audit_log_actor FOREIGN KEY (actor_id) REFERENCES users (id)
);
CREATE INDEX ix_audit_log_record ON audit_log (kind, record_id, id);

-- What was added before this starts with that. Its earlier changes were not kept.
INSERT INTO audit_log (kind, record_id, action, actor_id, happened_at, changes) SELECT 'USER', id, 'CREATED', created_by, created_at, '[]' FROM users;
INSERT INTO audit_log (kind, record_id, action, actor_id, happened_at, changes) SELECT 'CHILD', id, 'CREATED', created_by, created_at, '[]' FROM children;
INSERT INTO audit_log (kind, record_id, action, actor_id, happened_at, changes) SELECT 'CENTER', id, 'CREATED', created_by, created_at, '[]' FROM centers;
