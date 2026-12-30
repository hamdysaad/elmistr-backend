-- The providers are those that the code knows, so they have no name of their own and are not deleted, only switched off.
ALTER TABLE code_providers DROP COLUMN name;
ALTER TABLE code_providers DROP COLUMN deleted_at;
