-- When a token was exchanged for a new one. Null for one that was ended, such as by signing out.
ALTER TABLE refresh_tokens ADD COLUMN used_at DATETIME(6) NULL;
