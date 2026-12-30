-- What the apps say about the phone at sign-in, next to device_name. Empty for older sign-ins and for the dashboard.
ALTER TABLE refresh_tokens ADD COLUMN device_platform VARCHAR(20) NULL;
ALTER TABLE refresh_tokens ADD COLUMN device_os_version VARCHAR(50) NULL;
ALTER TABLE refresh_tokens ADD COLUMN device_app_version VARCHAR(50) NULL;
