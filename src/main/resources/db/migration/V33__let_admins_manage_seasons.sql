INSERT INTO role_permissions (role_id, permission) SELECT id, 'SEASON_UPDATE' FROM roles WHERE name = 'ADMIN';
