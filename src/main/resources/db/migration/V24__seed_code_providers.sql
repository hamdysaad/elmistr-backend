-- A channel can be switched off as a whole.
ALTER TABLE code_channels ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE;

-- One provider of each type, switched off. They have no keys, so they cannot be switched on before those are entered.
INSERT INTO code_providers (id, name, type, settings, secrets, created_at, updated_at)
SELECT '01a2c500-0000-7000-8000-000000000011', 'WhatsApp', 'WHATSAPP_CLOUD', '{}', '', CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6)
FROM code_channels WHERE channel = 'WHATSAPP' AND NOT EXISTS (SELECT 1 FROM code_providers WHERE type = 'WHATSAPP_CLOUD');
INSERT INTO code_providers (id, name, type, settings, secrets, created_at, updated_at)
SELECT '01a2c500-0000-7000-8000-000000000012', 'SMS Misr', 'SMS_MISR', '{}', '', CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6)
FROM code_channels WHERE channel = 'SMS' AND NOT EXISTS (SELECT 1 FROM code_providers WHERE type = 'SMS_MISR');
INSERT INTO code_providers (id, name, type, settings, secrets, created_at, updated_at)
SELECT '01a2c500-0000-7000-8000-000000000013', 'Twilio', 'TWILIO', '{}', '', CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6)
FROM code_channels WHERE channel = 'SMS' AND NOT EXISTS (SELECT 1 FROM code_providers WHERE type = 'TWILIO');
INSERT INTO code_providers (id, name, type, settings, secrets, created_at, updated_at)
SELECT '01a2c500-0000-7000-8000-000000000014', 'Email', 'SMTP',
       '{"host":"smtp.gmail.com","port":"587","username":"noreply@elmistr.com","fromEmail":"noreply@elmistr.com","fromName":"Elmistr"}',
       '', CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6)
FROM code_channels WHERE channel = 'EMAIL' AND NOT EXISTS (SELECT 1 FROM code_providers WHERE type = 'SMTP');
