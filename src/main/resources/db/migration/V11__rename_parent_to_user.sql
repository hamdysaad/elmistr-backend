-- An account no longer has to be a parent: users can study themselves, and children are optional.
UPDATE roles SET name = 'USER' WHERE name = 'PARENT';

-- STUDENT was never used by the apps. Anyone who has it becomes a user.
INSERT INTO user_roles (user_id, role_id)
SELECT held.user_id, target.id FROM user_roles held
JOIN roles student ON student.id = held.role_id AND student.name = 'STUDENT'
JOIN roles target ON target.name = 'USER'
WHERE NOT EXISTS (SELECT 1 FROM user_roles other WHERE other.user_id = held.user_id AND other.role_id = target.id);
DELETE FROM user_roles WHERE role_id = (SELECT id FROM roles WHERE name = 'STUDENT');
DELETE FROM role_permissions WHERE role_id = (SELECT id FROM roles WHERE name = 'STUDENT');
DELETE FROM roles WHERE name = 'STUDENT';

ALTER TABLE children RENAME COLUMN parent_id TO user_id;

-- For a user who studies.
ALTER TABLE users ADD COLUMN grade VARCHAR(20) NULL;
ALTER TABLE users ADD CONSTRAINT fk_users_grade FOREIGN KEY (grade) REFERENCES grades (code);
