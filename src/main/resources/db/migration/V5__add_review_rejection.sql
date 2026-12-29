-- What a teacher must fix before sending their photo and ID again. Null unless an admin turned them down.
ALTER TABLE users ADD COLUMN rejection_reason VARCHAR(500) NULL;
