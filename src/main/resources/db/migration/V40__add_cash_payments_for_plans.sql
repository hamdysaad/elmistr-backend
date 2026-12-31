-- Teachers can also pay an admin in cash, so these are no longer only from the stores. For cash, `created_by` is who received it.
ALTER TABLE store_payments RENAME TO plan_payments;
-- These three are null for cash.
ALTER TABLE plan_payments MODIFY COLUMN purchase_id VARCHAR(36) NULL;
ALTER TABLE plan_payments MODIFY COLUMN store VARCHAR(30) NULL;
ALTER TABLE plan_payments MODIFY COLUMN order_id VARCHAR(100) NULL;
-- The plan that was paid in cash. A purchase in a store has its own.
ALTER TABLE plan_payments ADD COLUMN teacher_plan_id VARCHAR(36) NULL;
ALTER TABLE plan_payments ADD CONSTRAINT fk_plan_payments_teacher_plan FOREIGN KEY (teacher_plan_id) REFERENCES teacher_plans (id);
