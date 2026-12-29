-- One permission for each kind of action. Every role keeps exactly what it could do before.
INSERT INTO role_permissions (role_id, permission) SELECT role_id, 'CHILD_READ' FROM role_permissions WHERE permission = 'USER_READ';
INSERT INTO role_permissions (role_id, permission) SELECT role_id, 'MEMBERSHIP_READ' FROM role_permissions WHERE permission = 'USER_READ';
INSERT INTO role_permissions (role_id, permission) SELECT role_id, 'TEACHING_UPDATE' FROM role_permissions WHERE permission = 'USER_UPDATE';
INSERT INTO role_permissions (role_id, permission) SELECT role_id, 'MEMBERSHIP_UPDATE' FROM role_permissions WHERE permission = 'USER_UPDATE';
INSERT INTO role_permissions (role_id, permission) SELECT role_id, 'TEACHER_REVIEW' FROM role_permissions WHERE permission = 'USER_STATUS_UPDATE';
INSERT INTO role_permissions (role_id, permission) SELECT role_id, 'CENTER_READ' FROM role_permissions WHERE permission = 'CENTER_MANAGE';
INSERT INTO role_permissions (role_id, permission) SELECT role_id, 'CENTER_CREATE' FROM role_permissions WHERE permission = 'CENTER_MANAGE';
INSERT INTO role_permissions (role_id, permission) SELECT role_id, 'CENTER_UPDATE' FROM role_permissions WHERE permission = 'CENTER_MANAGE';
INSERT INTO role_permissions (role_id, permission) SELECT role_id, 'CENTER_STATUS_UPDATE' FROM role_permissions WHERE permission = 'CENTER_MANAGE';
INSERT INTO role_permissions (role_id, permission) SELECT role_id, 'CENTER_DELETE' FROM role_permissions WHERE permission = 'CENTER_MANAGE';
INSERT INTO role_permissions (role_id, permission) SELECT role_id, 'CENTER_TEACHER_UPDATE' FROM role_permissions WHERE permission = 'CENTER_MANAGE';
INSERT INTO role_permissions (role_id, permission) SELECT role_id, 'CENTER_MEDIA_UPDATE' FROM role_permissions WHERE permission = 'CENTER_MANAGE';
INSERT INTO role_permissions (role_id, permission) SELECT a.role_id, 'CENTER_ACCOUNT_READ' FROM role_permissions a JOIN role_permissions b ON b.role_id = a.role_id WHERE a.permission = 'CENTER_MANAGE' AND b.permission = 'USER_READ';
INSERT INTO role_permissions (role_id, permission) SELECT a.role_id, 'CENTER_ACCOUNT_CREATE' FROM role_permissions a JOIN role_permissions b ON b.role_id = a.role_id WHERE a.permission = 'CENTER_MANAGE' AND b.permission = 'USER_CREATE';
INSERT INTO role_permissions (role_id, permission) SELECT a.role_id, 'CENTER_ACCOUNT_PASSWORD' FROM role_permissions a JOIN role_permissions b ON b.role_id = a.role_id WHERE a.permission = 'CENTER_MANAGE' AND b.permission = 'USER_UPDATE';
INSERT INTO role_permissions (role_id, permission) SELECT role_id, 'GRADE_READ' FROM role_permissions WHERE permission = 'GRADE_MANAGE';
INSERT INTO role_permissions (role_id, permission) SELECT role_id, 'GRADE_CREATE' FROM role_permissions WHERE permission = 'GRADE_MANAGE';
INSERT INTO role_permissions (role_id, permission) SELECT role_id, 'GRADE_UPDATE' FROM role_permissions WHERE permission = 'GRADE_MANAGE';
INSERT INTO role_permissions (role_id, permission) SELECT role_id, 'GRADE_DELETE' FROM role_permissions WHERE permission = 'GRADE_MANAGE';
INSERT INTO role_permissions (role_id, permission) SELECT role_id, 'SUBJECT_READ' FROM role_permissions WHERE permission = 'SUBJECT_MANAGE';
INSERT INTO role_permissions (role_id, permission) SELECT role_id, 'SUBJECT_CREATE' FROM role_permissions WHERE permission = 'SUBJECT_MANAGE';
INSERT INTO role_permissions (role_id, permission) SELECT role_id, 'SUBJECT_UPDATE' FROM role_permissions WHERE permission = 'SUBJECT_MANAGE';
INSERT INTO role_permissions (role_id, permission) SELECT role_id, 'SUBJECT_DELETE' FROM role_permissions WHERE permission = 'SUBJECT_MANAGE';
DELETE FROM role_permissions WHERE permission IN ('CENTER_MANAGE', 'GRADE_MANAGE', 'SUBJECT_MANAGE');

-- What people do with their own data, which until now only needed the role.
INSERT INTO role_permissions (role_id, permission) SELECT id, 'MY_CHILDREN_READ' FROM roles WHERE name = 'USER';
INSERT INTO role_permissions (role_id, permission) SELECT id, 'MY_CHILDREN_CREATE' FROM roles WHERE name = 'USER';
INSERT INTO role_permissions (role_id, permission) SELECT id, 'MY_CHILDREN_UPDATE' FROM roles WHERE name = 'USER';
INSERT INTO role_permissions (role_id, permission) SELECT id, 'MY_CHILDREN_DELETE' FROM roles WHERE name = 'USER';
INSERT INTO role_permissions (role_id, permission) SELECT id, 'MY_MEMBERSHIPS_READ' FROM roles WHERE name = 'USER';
INSERT INTO role_permissions (role_id, permission) SELECT id, 'MY_TEACHING_READ' FROM roles WHERE name = 'TEACHER';
INSERT INTO role_permissions (role_id, permission) SELECT id, 'MY_TEACHING_UPDATE' FROM roles WHERE name = 'TEACHER';
INSERT INTO role_permissions (role_id, permission) SELECT id, 'MY_DOCUMENTS_READ' FROM roles WHERE name = 'TEACHER';
INSERT INTO role_permissions (role_id, permission) SELECT id, 'MY_DOCUMENTS_UPDATE' FROM roles WHERE name = 'TEACHER';
INSERT INTO role_permissions (role_id, permission) SELECT id, 'MY_STUDENTS_READ' FROM roles WHERE name = 'TEACHER';
INSERT INTO role_permissions (role_id, permission) SELECT id, 'MY_STUDENTS_READ' FROM roles WHERE name = 'CENTER';
INSERT INTO role_permissions (role_id, permission) SELECT id, 'MY_CENTER_READ' FROM roles WHERE name = 'CENTER';
