-- Every id becomes a UUID: the ids of the entities, and every column that refers to one. audit_log keeps its own number.
--
-- The new ids are of version 7, which start with a time, so ordering by id is still the order in which records were added.
-- Those made here start with the old number instead, which comes before every id made from now on, and end with random digits.
--
-- MySQL cannot undo this halfway. Back up the database first. Older versions of the backend cannot read it afterwards.

-- 1. The database does not let a column change while a foreign key uses it.
ALTER TABLE role_permissions DROP CONSTRAINT fk_role_permissions_role;
ALTER TABLE user_roles DROP CONSTRAINT fk_user_roles_user;
ALTER TABLE user_roles DROP CONSTRAINT fk_user_roles_role;
ALTER TABLE social_accounts DROP CONSTRAINT fk_social_accounts_user;
ALTER TABLE refresh_tokens DROP CONSTRAINT fk_refresh_tokens_user;
ALTER TABLE password_resets DROP CONSTRAINT fk_password_resets_user;
ALTER TABLE teacher_subjects DROP CONSTRAINT fk_teacher_subjects_user;
ALTER TABLE children DROP CONSTRAINT fk_children_parent;
ALTER TABLE teacher_files DROP CONSTRAINT fk_teacher_files_user;
ALTER TABLE teaching_places DROP CONSTRAINT fk_teaching_places_user;
ALTER TABLE teacher_prices DROP CONSTRAINT fk_teacher_prices_user;
ALTER TABLE teacher_grades DROP CONSTRAINT fk_teacher_grades_user;
ALTER TABLE teacher_centers DROP CONSTRAINT fk_teacher_centers_user;
ALTER TABLE teacher_centers DROP CONSTRAINT fk_teacher_centers_center;
ALTER TABLE center_media DROP CONSTRAINT fk_center_media_center;
ALTER TABLE user_teachers DROP CONSTRAINT fk_user_teachers_user;
ALTER TABLE user_teachers DROP CONSTRAINT fk_user_teachers_teacher;
ALTER TABLE user_centers DROP CONSTRAINT fk_user_centers_user;
ALTER TABLE user_centers DROP CONSTRAINT fk_user_centers_center;
ALTER TABLE child_teachers DROP CONSTRAINT fk_child_teachers_child;
ALTER TABLE child_teachers DROP CONSTRAINT fk_child_teachers_teacher;
ALTER TABLE child_centers DROP CONSTRAINT fk_child_centers_child;
ALTER TABLE child_centers DROP CONSTRAINT fk_child_centers_center;
ALTER TABLE users DROP CONSTRAINT fk_users_managed_center;
ALTER TABLE users DROP CONSTRAINT fk_users_created_by;
ALTER TABLE users DROP CONSTRAINT fk_users_updated_by;
ALTER TABLE children DROP CONSTRAINT fk_children_created_by;
ALTER TABLE children DROP CONSTRAINT fk_children_updated_by;
ALTER TABLE centers DROP CONSTRAINT fk_centers_created_by;
ALTER TABLE centers DROP CONSTRAINT fk_centers_updated_by;
ALTER TABLE grades DROP CONSTRAINT fk_grades_created_by;
ALTER TABLE grades DROP CONSTRAINT fk_grades_updated_by;
ALTER TABLE subjects DROP CONSTRAINT fk_subjects_created_by;
ALTER TABLE subjects DROP CONSTRAINT fk_subjects_updated_by;
ALTER TABLE center_media DROP CONSTRAINT fk_center_media_created_by;
ALTER TABLE center_media DROP CONSTRAINT fk_center_media_updated_by;
ALTER TABLE teacher_files DROP CONSTRAINT fk_teacher_files_created_by;
ALTER TABLE teacher_files DROP CONSTRAINT fk_teacher_files_updated_by;
ALTER TABLE teaching_places DROP CONSTRAINT fk_teaching_places_created_by;
ALTER TABLE teaching_places DROP CONSTRAINT fk_teaching_places_updated_by;
ALTER TABLE teacher_prices DROP CONSTRAINT fk_teacher_prices_created_by;
ALTER TABLE teacher_prices DROP CONSTRAINT fk_teacher_prices_updated_by;
ALTER TABLE roles DROP CONSTRAINT fk_roles_created_by;
ALTER TABLE roles DROP CONSTRAINT fk_roles_updated_by;
ALTER TABLE audit_log DROP CONSTRAINT fk_audit_log_actor;
ALTER TABLE teaching_sessions DROP CONSTRAINT fk_teaching_sessions_teacher;
ALTER TABLE teaching_sessions DROP CONSTRAINT fk_teaching_sessions_created_by;
ALTER TABLE teaching_sessions DROP CONSTRAINT fk_teaching_sessions_updated_by;
ALTER TABLE teaching_groups DROP CONSTRAINT fk_teaching_groups_session;
ALTER TABLE teaching_groups DROP CONSTRAINT fk_teaching_groups_center;
ALTER TABLE teaching_groups DROP CONSTRAINT fk_teaching_groups_created_by;
ALTER TABLE teaching_groups DROP CONSTRAINT fk_teaching_groups_updated_by;
ALTER TABLE group_slots DROP CONSTRAINT fk_group_slots_group;
ALTER TABLE group_students DROP CONSTRAINT fk_group_students_group;
ALTER TABLE group_students DROP CONSTRAINT fk_group_students_user;
ALTER TABLE group_students DROP CONSTRAINT fk_group_students_child;
ALTER TABLE group_students DROP CONSTRAINT fk_group_students_created_by;
ALTER TABLE group_students DROP CONSTRAINT fk_group_students_updated_by;

-- 2. The numbers become text.
ALTER TABLE users MODIFY COLUMN id VARCHAR(36) NOT NULL;
ALTER TABLE users MODIFY COLUMN managed_center_id VARCHAR(36) NULL;
ALTER TABLE users MODIFY COLUMN created_by VARCHAR(36) NULL;
ALTER TABLE users MODIFY COLUMN updated_by VARCHAR(36) NULL;
ALTER TABLE roles MODIFY COLUMN id VARCHAR(36) NOT NULL;
ALTER TABLE roles MODIFY COLUMN created_by VARCHAR(36) NULL;
ALTER TABLE roles MODIFY COLUMN updated_by VARCHAR(36) NULL;
ALTER TABLE role_permissions MODIFY COLUMN role_id VARCHAR(36) NOT NULL;
ALTER TABLE user_roles MODIFY COLUMN user_id VARCHAR(36) NOT NULL;
ALTER TABLE user_roles MODIFY COLUMN role_id VARCHAR(36) NOT NULL;
ALTER TABLE social_accounts MODIFY COLUMN id VARCHAR(36) NOT NULL;
ALTER TABLE social_accounts MODIFY COLUMN user_id VARCHAR(36) NOT NULL;
ALTER TABLE refresh_tokens MODIFY COLUMN id VARCHAR(36) NOT NULL;
ALTER TABLE refresh_tokens MODIFY COLUMN user_id VARCHAR(36) NOT NULL;
ALTER TABLE password_resets MODIFY COLUMN id VARCHAR(36) NOT NULL;
ALTER TABLE password_resets MODIFY COLUMN user_id VARCHAR(36) NOT NULL;
ALTER TABLE teacher_subjects MODIFY COLUMN user_id VARCHAR(36) NOT NULL;
ALTER TABLE children MODIFY COLUMN id VARCHAR(36) NOT NULL;
ALTER TABLE children MODIFY COLUMN user_id VARCHAR(36) NOT NULL;
ALTER TABLE children MODIFY COLUMN created_by VARCHAR(36) NULL;
ALTER TABLE children MODIFY COLUMN updated_by VARCHAR(36) NULL;
ALTER TABLE phone_codes MODIFY COLUMN id VARCHAR(36) NOT NULL;
ALTER TABLE teacher_files MODIFY COLUMN id VARCHAR(36) NOT NULL;
ALTER TABLE teacher_files MODIFY COLUMN user_id VARCHAR(36) NOT NULL;
ALTER TABLE teacher_files MODIFY COLUMN created_by VARCHAR(36) NULL;
ALTER TABLE teacher_files MODIFY COLUMN updated_by VARCHAR(36) NULL;
ALTER TABLE teaching_places MODIFY COLUMN id VARCHAR(36) NOT NULL;
ALTER TABLE teaching_places MODIFY COLUMN user_id VARCHAR(36) NOT NULL;
ALTER TABLE teaching_places MODIFY COLUMN created_by VARCHAR(36) NULL;
ALTER TABLE teaching_places MODIFY COLUMN updated_by VARCHAR(36) NULL;
ALTER TABLE teacher_prices MODIFY COLUMN id VARCHAR(36) NOT NULL;
ALTER TABLE teacher_prices MODIFY COLUMN user_id VARCHAR(36) NOT NULL;
ALTER TABLE teacher_prices MODIFY COLUMN created_by VARCHAR(36) NULL;
ALTER TABLE teacher_prices MODIFY COLUMN updated_by VARCHAR(36) NULL;
ALTER TABLE teacher_grades MODIFY COLUMN user_id VARCHAR(36) NOT NULL;
ALTER TABLE grades MODIFY COLUMN id VARCHAR(36) NOT NULL;
ALTER TABLE grades MODIFY COLUMN created_by VARCHAR(36) NULL;
ALTER TABLE grades MODIFY COLUMN updated_by VARCHAR(36) NULL;
ALTER TABLE subjects MODIFY COLUMN id VARCHAR(36) NOT NULL;
ALTER TABLE subjects MODIFY COLUMN created_by VARCHAR(36) NULL;
ALTER TABLE subjects MODIFY COLUMN updated_by VARCHAR(36) NULL;
ALTER TABLE centers MODIFY COLUMN id VARCHAR(36) NOT NULL;
ALTER TABLE centers MODIFY COLUMN created_by VARCHAR(36) NULL;
ALTER TABLE centers MODIFY COLUMN updated_by VARCHAR(36) NULL;
ALTER TABLE teacher_centers MODIFY COLUMN user_id VARCHAR(36) NOT NULL;
ALTER TABLE teacher_centers MODIFY COLUMN center_id VARCHAR(36) NOT NULL;
ALTER TABLE center_media MODIFY COLUMN id VARCHAR(36) NOT NULL;
ALTER TABLE center_media MODIFY COLUMN center_id VARCHAR(36) NOT NULL;
ALTER TABLE center_media MODIFY COLUMN created_by VARCHAR(36) NULL;
ALTER TABLE center_media MODIFY COLUMN updated_by VARCHAR(36) NULL;
ALTER TABLE user_teachers MODIFY COLUMN user_id VARCHAR(36) NOT NULL;
ALTER TABLE user_teachers MODIFY COLUMN teacher_id VARCHAR(36) NOT NULL;
ALTER TABLE user_centers MODIFY COLUMN user_id VARCHAR(36) NOT NULL;
ALTER TABLE user_centers MODIFY COLUMN center_id VARCHAR(36) NOT NULL;
ALTER TABLE child_teachers MODIFY COLUMN child_id VARCHAR(36) NOT NULL;
ALTER TABLE child_teachers MODIFY COLUMN teacher_id VARCHAR(36) NOT NULL;
ALTER TABLE child_centers MODIFY COLUMN child_id VARCHAR(36) NOT NULL;
ALTER TABLE child_centers MODIFY COLUMN center_id VARCHAR(36) NOT NULL;
ALTER TABLE audit_log MODIFY COLUMN record_id VARCHAR(36) NOT NULL;
ALTER TABLE audit_log MODIFY COLUMN actor_id VARCHAR(36) NULL;
ALTER TABLE teaching_sessions MODIFY COLUMN id VARCHAR(36) NOT NULL;
ALTER TABLE teaching_sessions MODIFY COLUMN teacher_id VARCHAR(36) NOT NULL;
ALTER TABLE teaching_sessions MODIFY COLUMN created_by VARCHAR(36) NULL;
ALTER TABLE teaching_sessions MODIFY COLUMN updated_by VARCHAR(36) NULL;
ALTER TABLE teaching_groups MODIFY COLUMN id VARCHAR(36) NOT NULL;
ALTER TABLE teaching_groups MODIFY COLUMN session_id VARCHAR(36) NOT NULL;
ALTER TABLE teaching_groups MODIFY COLUMN center_id VARCHAR(36) NULL;
ALTER TABLE teaching_groups MODIFY COLUMN created_by VARCHAR(36) NULL;
ALTER TABLE teaching_groups MODIFY COLUMN updated_by VARCHAR(36) NULL;
ALTER TABLE group_slots MODIFY COLUMN id VARCHAR(36) NOT NULL;
ALTER TABLE group_slots MODIFY COLUMN group_id VARCHAR(36) NOT NULL;
ALTER TABLE group_students MODIFY COLUMN id VARCHAR(36) NOT NULL;
ALTER TABLE group_students MODIFY COLUMN group_id VARCHAR(36) NOT NULL;
ALTER TABLE group_students MODIFY COLUMN user_id VARCHAR(36) NULL;
ALTER TABLE group_students MODIFY COLUMN child_id VARCHAR(36) NULL;
ALTER TABLE group_students MODIFY COLUMN created_by VARCHAR(36) NULL;
ALTER TABLE group_students MODIFY COLUMN updated_by VARCHAR(36) NULL;

-- 3. A new id for every record.
CREATE TABLE new_ids (
    kind   VARCHAR(30) NOT NULL,
    old_id VARCHAR(36) NOT NULL,
    new_id VARCHAR(36) NOT NULL,
    PRIMARY KEY (kind, old_id)
);
INSERT INTO new_ids (kind, old_id, new_id) SELECT 'users', id, CONCAT(SUBSTRING(LPAD(id, 12, '0'), 1, 8), '-', SUBSTRING(LPAD(id, 12, '0'), 9, 4), '-7', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-8', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-', LPAD(CAST(FLOOR(RAND() * 1000000000000) AS DECIMAL(12)), 12, '0')) FROM users;
INSERT INTO new_ids (kind, old_id, new_id) SELECT 'roles', id, CONCAT(SUBSTRING(LPAD(id, 12, '0'), 1, 8), '-', SUBSTRING(LPAD(id, 12, '0'), 9, 4), '-7', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-8', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-', LPAD(CAST(FLOOR(RAND() * 1000000000000) AS DECIMAL(12)), 12, '0')) FROM roles;
INSERT INTO new_ids (kind, old_id, new_id) SELECT 'social_accounts', id, CONCAT(SUBSTRING(LPAD(id, 12, '0'), 1, 8), '-', SUBSTRING(LPAD(id, 12, '0'), 9, 4), '-7', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-8', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-', LPAD(CAST(FLOOR(RAND() * 1000000000000) AS DECIMAL(12)), 12, '0')) FROM social_accounts;
INSERT INTO new_ids (kind, old_id, new_id) SELECT 'refresh_tokens', id, CONCAT(SUBSTRING(LPAD(id, 12, '0'), 1, 8), '-', SUBSTRING(LPAD(id, 12, '0'), 9, 4), '-7', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-8', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-', LPAD(CAST(FLOOR(RAND() * 1000000000000) AS DECIMAL(12)), 12, '0')) FROM refresh_tokens;
INSERT INTO new_ids (kind, old_id, new_id) SELECT 'password_resets', id, CONCAT(SUBSTRING(LPAD(id, 12, '0'), 1, 8), '-', SUBSTRING(LPAD(id, 12, '0'), 9, 4), '-7', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-8', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-', LPAD(CAST(FLOOR(RAND() * 1000000000000) AS DECIMAL(12)), 12, '0')) FROM password_resets;
INSERT INTO new_ids (kind, old_id, new_id) SELECT 'children', id, CONCAT(SUBSTRING(LPAD(id, 12, '0'), 1, 8), '-', SUBSTRING(LPAD(id, 12, '0'), 9, 4), '-7', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-8', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-', LPAD(CAST(FLOOR(RAND() * 1000000000000) AS DECIMAL(12)), 12, '0')) FROM children;
INSERT INTO new_ids (kind, old_id, new_id) SELECT 'phone_codes', id, CONCAT(SUBSTRING(LPAD(id, 12, '0'), 1, 8), '-', SUBSTRING(LPAD(id, 12, '0'), 9, 4), '-7', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-8', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-', LPAD(CAST(FLOOR(RAND() * 1000000000000) AS DECIMAL(12)), 12, '0')) FROM phone_codes;
INSERT INTO new_ids (kind, old_id, new_id) SELECT 'teacher_files', id, CONCAT(SUBSTRING(LPAD(id, 12, '0'), 1, 8), '-', SUBSTRING(LPAD(id, 12, '0'), 9, 4), '-7', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-8', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-', LPAD(CAST(FLOOR(RAND() * 1000000000000) AS DECIMAL(12)), 12, '0')) FROM teacher_files;
INSERT INTO new_ids (kind, old_id, new_id) SELECT 'teaching_places', id, CONCAT(SUBSTRING(LPAD(id, 12, '0'), 1, 8), '-', SUBSTRING(LPAD(id, 12, '0'), 9, 4), '-7', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-8', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-', LPAD(CAST(FLOOR(RAND() * 1000000000000) AS DECIMAL(12)), 12, '0')) FROM teaching_places;
INSERT INTO new_ids (kind, old_id, new_id) SELECT 'teacher_prices', id, CONCAT(SUBSTRING(LPAD(id, 12, '0'), 1, 8), '-', SUBSTRING(LPAD(id, 12, '0'), 9, 4), '-7', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-8', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-', LPAD(CAST(FLOOR(RAND() * 1000000000000) AS DECIMAL(12)), 12, '0')) FROM teacher_prices;
INSERT INTO new_ids (kind, old_id, new_id) SELECT 'grades', id, CONCAT(SUBSTRING(LPAD(id, 12, '0'), 1, 8), '-', SUBSTRING(LPAD(id, 12, '0'), 9, 4), '-7', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-8', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-', LPAD(CAST(FLOOR(RAND() * 1000000000000) AS DECIMAL(12)), 12, '0')) FROM grades;
INSERT INTO new_ids (kind, old_id, new_id) SELECT 'subjects', id, CONCAT(SUBSTRING(LPAD(id, 12, '0'), 1, 8), '-', SUBSTRING(LPAD(id, 12, '0'), 9, 4), '-7', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-8', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-', LPAD(CAST(FLOOR(RAND() * 1000000000000) AS DECIMAL(12)), 12, '0')) FROM subjects;
INSERT INTO new_ids (kind, old_id, new_id) SELECT 'centers', id, CONCAT(SUBSTRING(LPAD(id, 12, '0'), 1, 8), '-', SUBSTRING(LPAD(id, 12, '0'), 9, 4), '-7', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-8', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-', LPAD(CAST(FLOOR(RAND() * 1000000000000) AS DECIMAL(12)), 12, '0')) FROM centers;
INSERT INTO new_ids (kind, old_id, new_id) SELECT 'center_media', id, CONCAT(SUBSTRING(LPAD(id, 12, '0'), 1, 8), '-', SUBSTRING(LPAD(id, 12, '0'), 9, 4), '-7', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-8', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-', LPAD(CAST(FLOOR(RAND() * 1000000000000) AS DECIMAL(12)), 12, '0')) FROM center_media;
INSERT INTO new_ids (kind, old_id, new_id) SELECT 'teaching_sessions', id, CONCAT(SUBSTRING(LPAD(id, 12, '0'), 1, 8), '-', SUBSTRING(LPAD(id, 12, '0'), 9, 4), '-7', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-8', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-', LPAD(CAST(FLOOR(RAND() * 1000000000000) AS DECIMAL(12)), 12, '0')) FROM teaching_sessions;
INSERT INTO new_ids (kind, old_id, new_id) SELECT 'teaching_groups', id, CONCAT(SUBSTRING(LPAD(id, 12, '0'), 1, 8), '-', SUBSTRING(LPAD(id, 12, '0'), 9, 4), '-7', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-8', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-', LPAD(CAST(FLOOR(RAND() * 1000000000000) AS DECIMAL(12)), 12, '0')) FROM teaching_groups;
INSERT INTO new_ids (kind, old_id, new_id) SELECT 'group_slots', id, CONCAT(SUBSTRING(LPAD(id, 12, '0'), 1, 8), '-', SUBSTRING(LPAD(id, 12, '0'), 9, 4), '-7', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-8', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-', LPAD(CAST(FLOOR(RAND() * 1000000000000) AS DECIMAL(12)), 12, '0')) FROM group_slots;
INSERT INTO new_ids (kind, old_id, new_id) SELECT 'group_students', id, CONCAT(SUBSTRING(LPAD(id, 12, '0'), 1, 8), '-', SUBSTRING(LPAD(id, 12, '0'), 9, 4), '-7', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-8', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-', LPAD(CAST(FLOOR(RAND() * 1000000000000) AS DECIMAL(12)), 12, '0')) FROM group_students;
-- The log also has records that were deleted for good.
INSERT INTO new_ids (kind, old_id, new_id) SELECT 'users', l.record_id, CONCAT(SUBSTRING(LPAD(l.record_id, 12, '0'), 1, 8), '-', SUBSTRING(LPAD(l.record_id, 12, '0'), 9, 4), '-7', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-8', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-', LPAD(CAST(FLOOR(RAND() * 1000000000000) AS DECIMAL(12)), 12, '0')) FROM (SELECT DISTINCT record_id FROM audit_log WHERE kind = 'USER') l
WHERE NOT EXISTS (SELECT 1 FROM new_ids n WHERE n.kind = 'users' AND n.old_id = l.record_id);
INSERT INTO new_ids (kind, old_id, new_id) SELECT 'children', l.record_id, CONCAT(SUBSTRING(LPAD(l.record_id, 12, '0'), 1, 8), '-', SUBSTRING(LPAD(l.record_id, 12, '0'), 9, 4), '-7', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-8', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-', LPAD(CAST(FLOOR(RAND() * 1000000000000) AS DECIMAL(12)), 12, '0')) FROM (SELECT DISTINCT record_id FROM audit_log WHERE kind = 'CHILD') l
WHERE NOT EXISTS (SELECT 1 FROM new_ids n WHERE n.kind = 'children' AND n.old_id = l.record_id);
INSERT INTO new_ids (kind, old_id, new_id) SELECT 'centers', l.record_id, CONCAT(SUBSTRING(LPAD(l.record_id, 12, '0'), 1, 8), '-', SUBSTRING(LPAD(l.record_id, 12, '0'), 9, 4), '-7', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-8', LPAD(CAST(FLOOR(RAND() * 1000) AS DECIMAL(3)), 3, '0'), '-', LPAD(CAST(FLOOR(RAND() * 1000000000000) AS DECIMAL(12)), 12, '0')) FROM (SELECT DISTINCT record_id FROM audit_log WHERE kind = 'CENTER') l
WHERE NOT EXISTS (SELECT 1 FROM new_ids n WHERE n.kind = 'centers' AND n.old_id = l.record_id);

-- 4. Everything gets its new id.
UPDATE users SET id = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = users.id),
    managed_center_id = (SELECT new_id FROM new_ids WHERE kind = 'centers' AND old_id = users.managed_center_id),
    created_by = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = users.created_by),
    updated_by = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = users.updated_by);
UPDATE roles SET id = (SELECT new_id FROM new_ids WHERE kind = 'roles' AND old_id = roles.id),
    created_by = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = roles.created_by),
    updated_by = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = roles.updated_by);
UPDATE role_permissions SET role_id = (SELECT new_id FROM new_ids WHERE kind = 'roles' AND old_id = role_permissions.role_id);
UPDATE user_roles SET user_id = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = user_roles.user_id),
    role_id = (SELECT new_id FROM new_ids WHERE kind = 'roles' AND old_id = user_roles.role_id);
UPDATE social_accounts SET id = (SELECT new_id FROM new_ids WHERE kind = 'social_accounts' AND old_id = social_accounts.id),
    user_id = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = social_accounts.user_id);
UPDATE refresh_tokens SET id = (SELECT new_id FROM new_ids WHERE kind = 'refresh_tokens' AND old_id = refresh_tokens.id),
    user_id = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = refresh_tokens.user_id);
UPDATE password_resets SET id = (SELECT new_id FROM new_ids WHERE kind = 'password_resets' AND old_id = password_resets.id),
    user_id = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = password_resets.user_id);
UPDATE teacher_subjects SET user_id = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = teacher_subjects.user_id);
UPDATE children SET id = (SELECT new_id FROM new_ids WHERE kind = 'children' AND old_id = children.id),
    user_id = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = children.user_id),
    created_by = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = children.created_by),
    updated_by = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = children.updated_by);
UPDATE phone_codes SET id = (SELECT new_id FROM new_ids WHERE kind = 'phone_codes' AND old_id = phone_codes.id);
UPDATE teacher_files SET id = (SELECT new_id FROM new_ids WHERE kind = 'teacher_files' AND old_id = teacher_files.id),
    user_id = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = teacher_files.user_id),
    created_by = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = teacher_files.created_by),
    updated_by = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = teacher_files.updated_by);
UPDATE teaching_places SET id = (SELECT new_id FROM new_ids WHERE kind = 'teaching_places' AND old_id = teaching_places.id),
    user_id = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = teaching_places.user_id),
    created_by = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = teaching_places.created_by),
    updated_by = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = teaching_places.updated_by);
UPDATE teacher_prices SET id = (SELECT new_id FROM new_ids WHERE kind = 'teacher_prices' AND old_id = teacher_prices.id),
    user_id = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = teacher_prices.user_id),
    created_by = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = teacher_prices.created_by),
    updated_by = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = teacher_prices.updated_by);
UPDATE teacher_grades SET user_id = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = teacher_grades.user_id);
UPDATE grades SET id = (SELECT new_id FROM new_ids WHERE kind = 'grades' AND old_id = grades.id),
    created_by = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = grades.created_by),
    updated_by = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = grades.updated_by);
UPDATE subjects SET id = (SELECT new_id FROM new_ids WHERE kind = 'subjects' AND old_id = subjects.id),
    created_by = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = subjects.created_by),
    updated_by = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = subjects.updated_by);
UPDATE centers SET id = (SELECT new_id FROM new_ids WHERE kind = 'centers' AND old_id = centers.id),
    created_by = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = centers.created_by),
    updated_by = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = centers.updated_by);
UPDATE teacher_centers SET user_id = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = teacher_centers.user_id),
    center_id = (SELECT new_id FROM new_ids WHERE kind = 'centers' AND old_id = teacher_centers.center_id);
UPDATE center_media SET id = (SELECT new_id FROM new_ids WHERE kind = 'center_media' AND old_id = center_media.id),
    center_id = (SELECT new_id FROM new_ids WHERE kind = 'centers' AND old_id = center_media.center_id),
    created_by = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = center_media.created_by),
    updated_by = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = center_media.updated_by);
UPDATE user_teachers SET user_id = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = user_teachers.user_id),
    teacher_id = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = user_teachers.teacher_id);
UPDATE user_centers SET user_id = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = user_centers.user_id),
    center_id = (SELECT new_id FROM new_ids WHERE kind = 'centers' AND old_id = user_centers.center_id);
UPDATE child_teachers SET child_id = (SELECT new_id FROM new_ids WHERE kind = 'children' AND old_id = child_teachers.child_id),
    teacher_id = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = child_teachers.teacher_id);
UPDATE child_centers SET child_id = (SELECT new_id FROM new_ids WHERE kind = 'children' AND old_id = child_centers.child_id),
    center_id = (SELECT new_id FROM new_ids WHERE kind = 'centers' AND old_id = child_centers.center_id);
UPDATE audit_log SET actor_id = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = audit_log.actor_id);
UPDATE teaching_sessions SET id = (SELECT new_id FROM new_ids WHERE kind = 'teaching_sessions' AND old_id = teaching_sessions.id),
    teacher_id = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = teaching_sessions.teacher_id),
    created_by = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = teaching_sessions.created_by),
    updated_by = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = teaching_sessions.updated_by);
UPDATE teaching_groups SET id = (SELECT new_id FROM new_ids WHERE kind = 'teaching_groups' AND old_id = teaching_groups.id),
    session_id = (SELECT new_id FROM new_ids WHERE kind = 'teaching_sessions' AND old_id = teaching_groups.session_id),
    center_id = (SELECT new_id FROM new_ids WHERE kind = 'centers' AND old_id = teaching_groups.center_id),
    created_by = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = teaching_groups.created_by),
    updated_by = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = teaching_groups.updated_by);
UPDATE group_slots SET id = (SELECT new_id FROM new_ids WHERE kind = 'group_slots' AND old_id = group_slots.id),
    group_id = (SELECT new_id FROM new_ids WHERE kind = 'teaching_groups' AND old_id = group_slots.group_id);
UPDATE group_students SET id = (SELECT new_id FROM new_ids WHERE kind = 'group_students' AND old_id = group_students.id),
    group_id = (SELECT new_id FROM new_ids WHERE kind = 'teaching_groups' AND old_id = group_students.group_id),
    user_id = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = group_students.user_id),
    child_id = (SELECT new_id FROM new_ids WHERE kind = 'children' AND old_id = group_students.child_id),
    created_by = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = group_students.created_by),
    updated_by = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = group_students.updated_by);
UPDATE audit_log SET record_id = (SELECT new_id FROM new_ids WHERE kind = 'users' AND old_id = audit_log.record_id) WHERE kind = 'USER';
UPDATE audit_log SET record_id = (SELECT new_id FROM new_ids WHERE kind = 'children' AND old_id = audit_log.record_id) WHERE kind = 'CHILD';
UPDATE audit_log SET record_id = (SELECT new_id FROM new_ids WHERE kind = 'centers' AND old_id = audit_log.record_id) WHERE kind = 'CENTER';
DROP TABLE new_ids;

-- 5. The foreign keys, as they were.
ALTER TABLE role_permissions ADD CONSTRAINT fk_role_permissions_role FOREIGN KEY (role_id) REFERENCES roles (id);
ALTER TABLE user_roles ADD CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id);
ALTER TABLE user_roles ADD CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles (id);
ALTER TABLE social_accounts ADD CONSTRAINT fk_social_accounts_user FOREIGN KEY (user_id) REFERENCES users (id);
ALTER TABLE refresh_tokens ADD CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users (id);
ALTER TABLE password_resets ADD CONSTRAINT fk_password_resets_user FOREIGN KEY (user_id) REFERENCES users (id);
ALTER TABLE teacher_subjects ADD CONSTRAINT fk_teacher_subjects_user FOREIGN KEY (user_id) REFERENCES users (id);
ALTER TABLE children ADD CONSTRAINT fk_children_parent FOREIGN KEY (user_id) REFERENCES users (id);
ALTER TABLE teacher_files ADD CONSTRAINT fk_teacher_files_user FOREIGN KEY (user_id) REFERENCES users (id);
ALTER TABLE teaching_places ADD CONSTRAINT fk_teaching_places_user FOREIGN KEY (user_id) REFERENCES users (id);
ALTER TABLE teacher_prices ADD CONSTRAINT fk_teacher_prices_user FOREIGN KEY (user_id) REFERENCES users (id);
ALTER TABLE teacher_grades ADD CONSTRAINT fk_teacher_grades_user FOREIGN KEY (user_id) REFERENCES users (id);
ALTER TABLE teacher_centers ADD CONSTRAINT fk_teacher_centers_user FOREIGN KEY (user_id) REFERENCES users (id);
ALTER TABLE teacher_centers ADD CONSTRAINT fk_teacher_centers_center FOREIGN KEY (center_id) REFERENCES centers (id);
ALTER TABLE center_media ADD CONSTRAINT fk_center_media_center FOREIGN KEY (center_id) REFERENCES centers (id) ON DELETE CASCADE;
ALTER TABLE user_teachers ADD CONSTRAINT fk_user_teachers_user FOREIGN KEY (user_id) REFERENCES users (id);
ALTER TABLE user_teachers ADD CONSTRAINT fk_user_teachers_teacher FOREIGN KEY (teacher_id) REFERENCES users (id);
ALTER TABLE user_centers ADD CONSTRAINT fk_user_centers_user FOREIGN KEY (user_id) REFERENCES users (id);
ALTER TABLE user_centers ADD CONSTRAINT fk_user_centers_center FOREIGN KEY (center_id) REFERENCES centers (id);
ALTER TABLE child_teachers ADD CONSTRAINT fk_child_teachers_child FOREIGN KEY (child_id) REFERENCES children (id);
ALTER TABLE child_teachers ADD CONSTRAINT fk_child_teachers_teacher FOREIGN KEY (teacher_id) REFERENCES users (id);
ALTER TABLE child_centers ADD CONSTRAINT fk_child_centers_child FOREIGN KEY (child_id) REFERENCES children (id);
ALTER TABLE child_centers ADD CONSTRAINT fk_child_centers_center FOREIGN KEY (center_id) REFERENCES centers (id);
ALTER TABLE users ADD CONSTRAINT fk_users_managed_center FOREIGN KEY (managed_center_id) REFERENCES centers (id);
ALTER TABLE users ADD CONSTRAINT fk_users_created_by FOREIGN KEY (created_by) REFERENCES users (id);
ALTER TABLE users ADD CONSTRAINT fk_users_updated_by FOREIGN KEY (updated_by) REFERENCES users (id);
ALTER TABLE children ADD CONSTRAINT fk_children_created_by FOREIGN KEY (created_by) REFERENCES users (id);
ALTER TABLE children ADD CONSTRAINT fk_children_updated_by FOREIGN KEY (updated_by) REFERENCES users (id);
ALTER TABLE centers ADD CONSTRAINT fk_centers_created_by FOREIGN KEY (created_by) REFERENCES users (id);
ALTER TABLE centers ADD CONSTRAINT fk_centers_updated_by FOREIGN KEY (updated_by) REFERENCES users (id);
ALTER TABLE grades ADD CONSTRAINT fk_grades_created_by FOREIGN KEY (created_by) REFERENCES users (id);
ALTER TABLE grades ADD CONSTRAINT fk_grades_updated_by FOREIGN KEY (updated_by) REFERENCES users (id);
ALTER TABLE subjects ADD CONSTRAINT fk_subjects_created_by FOREIGN KEY (created_by) REFERENCES users (id);
ALTER TABLE subjects ADD CONSTRAINT fk_subjects_updated_by FOREIGN KEY (updated_by) REFERENCES users (id);
ALTER TABLE center_media ADD CONSTRAINT fk_center_media_created_by FOREIGN KEY (created_by) REFERENCES users (id);
ALTER TABLE center_media ADD CONSTRAINT fk_center_media_updated_by FOREIGN KEY (updated_by) REFERENCES users (id);
ALTER TABLE teacher_files ADD CONSTRAINT fk_teacher_files_created_by FOREIGN KEY (created_by) REFERENCES users (id);
ALTER TABLE teacher_files ADD CONSTRAINT fk_teacher_files_updated_by FOREIGN KEY (updated_by) REFERENCES users (id);
ALTER TABLE teaching_places ADD CONSTRAINT fk_teaching_places_created_by FOREIGN KEY (created_by) REFERENCES users (id);
ALTER TABLE teaching_places ADD CONSTRAINT fk_teaching_places_updated_by FOREIGN KEY (updated_by) REFERENCES users (id);
ALTER TABLE teacher_prices ADD CONSTRAINT fk_teacher_prices_created_by FOREIGN KEY (created_by) REFERENCES users (id);
ALTER TABLE teacher_prices ADD CONSTRAINT fk_teacher_prices_updated_by FOREIGN KEY (updated_by) REFERENCES users (id);
ALTER TABLE roles ADD CONSTRAINT fk_roles_created_by FOREIGN KEY (created_by) REFERENCES users (id);
ALTER TABLE roles ADD CONSTRAINT fk_roles_updated_by FOREIGN KEY (updated_by) REFERENCES users (id);
ALTER TABLE audit_log ADD CONSTRAINT fk_audit_log_actor FOREIGN KEY (actor_id) REFERENCES users (id);
ALTER TABLE teaching_sessions ADD CONSTRAINT fk_teaching_sessions_teacher FOREIGN KEY (teacher_id) REFERENCES users (id);
ALTER TABLE teaching_sessions ADD CONSTRAINT fk_teaching_sessions_created_by FOREIGN KEY (created_by) REFERENCES users (id);
ALTER TABLE teaching_sessions ADD CONSTRAINT fk_teaching_sessions_updated_by FOREIGN KEY (updated_by) REFERENCES users (id);
ALTER TABLE teaching_groups ADD CONSTRAINT fk_teaching_groups_session FOREIGN KEY (session_id) REFERENCES teaching_sessions (id);
ALTER TABLE teaching_groups ADD CONSTRAINT fk_teaching_groups_center FOREIGN KEY (center_id) REFERENCES centers (id);
ALTER TABLE teaching_groups ADD CONSTRAINT fk_teaching_groups_created_by FOREIGN KEY (created_by) REFERENCES users (id);
ALTER TABLE teaching_groups ADD CONSTRAINT fk_teaching_groups_updated_by FOREIGN KEY (updated_by) REFERENCES users (id);
ALTER TABLE group_slots ADD CONSTRAINT fk_group_slots_group FOREIGN KEY (group_id) REFERENCES teaching_groups (id);
ALTER TABLE group_students ADD CONSTRAINT fk_group_students_group FOREIGN KEY (group_id) REFERENCES teaching_groups (id);
ALTER TABLE group_students ADD CONSTRAINT fk_group_students_user FOREIGN KEY (user_id) REFERENCES users (id);
ALTER TABLE group_students ADD CONSTRAINT fk_group_students_child FOREIGN KEY (child_id) REFERENCES children (id) ON DELETE CASCADE;
ALTER TABLE group_students ADD CONSTRAINT fk_group_students_created_by FOREIGN KEY (created_by) REFERENCES users (id);
ALTER TABLE group_students ADD CONSTRAINT fk_group_students_updated_by FOREIGN KEY (updated_by) REFERENCES users (id);
