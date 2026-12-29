INSERT INTO role_permissions (role_id, permission) SELECT id, 'RECORD_RESTORE' FROM roles WHERE name = 'ADMIN';
