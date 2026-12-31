-- The last day that the student has paid for. Null when nothing is paid.
ALTER TABLE group_students ADD COLUMN paid_until DATE NULL;

-- When they paid was not kept, so those who paid for more than one session count as paid until the season ends.
UPDATE group_students SET paid_until = (
    SELECT s.end_date FROM teaching_groups g JOIN seasons s ON s.id = g.season_id WHERE g.id = group_students.group_id
) WHERE paid_in_cash = TRUE AND pays_for <> 'ONE_SESSION' AND left_at IS NULL;

-- Teachers will pay for plans in the app stores. Nobody could use this table: it needed a gateway that is not switched on.
DROP TABLE plan_payments;
