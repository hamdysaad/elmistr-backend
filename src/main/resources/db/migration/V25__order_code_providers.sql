-- The order in which providers are tried. Equal ones are in the order in which they were added.
ALTER TABLE code_providers ADD COLUMN sort_order INT NOT NULL DEFAULT 0;
