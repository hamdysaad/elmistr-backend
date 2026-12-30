-- A period with a start and an end is a season. A session is one lesson, see V29.
ALTER TABLE teaching_sessions RENAME TO seasons;
ALTER TABLE teaching_groups RENAME COLUMN session_id TO season_id;
UPDATE role_permissions SET permission = 'MY_SEASONS_READ' WHERE permission = 'MY_SESSIONS_READ';
UPDATE role_permissions SET permission = 'MY_SEASONS_UPDATE' WHERE permission = 'MY_SESSIONS_UPDATE';
