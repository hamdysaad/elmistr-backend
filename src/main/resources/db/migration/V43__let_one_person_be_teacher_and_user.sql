-- One phone number or email can have two accounts: one of a teacher and one of a user, each with its own password and data.
-- An account that is both, or of an admin or a center, still has them alone. That is also what a new row is until the backend says otherwise.
ALTER TABLE users ADD COLUMN in_teacher_app BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE users ADD COLUMN in_user_app BOOLEAN NOT NULL DEFAULT TRUE;
UPDATE users SET in_teacher_app = FALSE WHERE NOT EXISTS (
    SELECT 1 FROM user_roles held JOIN roles r ON r.id = held.role_id WHERE held.user_id = users.id AND r.name <> 'USER'
);
UPDATE users SET in_user_app = FALSE WHERE EXISTS (
    SELECT 1 FROM user_roles held WHERE held.user_id = users.id
) AND NOT EXISTS (
    SELECT 1 FROM user_roles held JOIN roles r ON r.id = held.role_id WHERE held.user_id = users.id AND r.name <> 'TEACHER'
);

-- The database works these out itself, so two requests at the same moment cannot take a number or email twice.
ALTER TABLE users ADD COLUMN teacher_phone VARCHAR(20) GENERATED ALWAYS AS (CASE WHEN in_teacher_app THEN phone END);
ALTER TABLE users ADD COLUMN user_phone VARCHAR(20) GENERATED ALWAYS AS (CASE WHEN in_user_app THEN phone END);
ALTER TABLE users ADD COLUMN teacher_email VARCHAR(254) GENERATED ALWAYS AS (CASE WHEN in_teacher_app THEN email END);
ALTER TABLE users ADD COLUMN user_email VARCHAR(254) GENERATED ALWAYS AS (CASE WHEN in_user_app THEN email END);
ALTER TABLE users ADD CONSTRAINT uk_users_teacher_phone UNIQUE (teacher_phone);
ALTER TABLE users ADD CONSTRAINT uk_users_user_phone UNIQUE (user_phone);
ALTER TABLE users ADD CONSTRAINT uk_users_teacher_email UNIQUE (teacher_email);
ALTER TABLE users ADD CONSTRAINT uk_users_user_email UNIQUE (user_email);
ALTER TABLE users DROP CONSTRAINT uk_users_phone;
ALTER TABLE users DROP CONSTRAINT uk_users_email;
CREATE INDEX ix_users_phone ON users (phone);
CREATE INDEX ix_users_email ON users (email);

-- The same goes for a Google, Apple or Facebook account. The app is null when the account here is in both.
ALTER TABLE social_accounts ADD COLUMN app VARCHAR(20) NULL;
UPDATE social_accounts SET app = 'TEACHER' WHERE user_id IN (SELECT id FROM users WHERE in_user_app = FALSE);
UPDATE social_accounts SET app = 'USER' WHERE user_id IN (SELECT id FROM users WHERE in_teacher_app = FALSE);
ALTER TABLE social_accounts ADD CONSTRAINT uk_social_provider_user_app UNIQUE (provider, provider_user_id, app);
ALTER TABLE social_accounts DROP CONSTRAINT uk_social_provider_user;
