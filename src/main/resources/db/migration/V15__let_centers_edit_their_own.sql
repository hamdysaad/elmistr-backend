-- Centers change their own details, images and videos, and add and remove their own students.
INSERT INTO role_permissions (role_id, permission) SELECT id, 'MY_CENTER_UPDATE' FROM roles WHERE name = 'CENTER';
INSERT INTO role_permissions (role_id, permission) SELECT id, 'MY_STUDENTS_UPDATE' FROM roles WHERE name = 'CENTER';
