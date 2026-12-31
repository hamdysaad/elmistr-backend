-- A parent asks a teacher for a place in a group, or for free times. Amounts are whole EGP everywhere.
CREATE TABLE bookings (
    id              VARCHAR(36)  NOT NULL,
    teacher_id      VARCHAR(36)  NOT NULL,
    -- Who asked and pays. The student is the child, or this user when that is null.
    user_id         VARCHAR(36)  NOT NULL,
    child_id        VARCHAR(36)  NULL,
    -- Of the day it was asked, so it can be read after the child is deleted.
    student_name    VARCHAR(160) NOT NULL,
    student_grade   VARCHAR(20)  NULL,
    season_id       VARCHAR(36)  NOT NULL,
    -- Null while the parent asked for free times and the teacher has not chosen a group.
    group_id        VARCHAR(36)  NULL,
    place           VARCHAR(20)  NOT NULL,
    length          VARCHAR(20)  NOT NULL,
    sessions        INT          NOT NULL,
    price           INT          NOT NULL,
    total           INT          NOT NULL,
    -- What the parent asked for. It differs when the teacher offered another group.
    asked_group_id  VARCHAR(36)  NULL,
    asked_place     VARCHAR(20)  NOT NULL,
    asked_sessions  INT          NOT NULL,
    asked_price     INT          NOT NULL,
    asked_total     INT          NOT NULL,
    note            VARCHAR(500) NULL,
    status          VARCHAR(20)  NOT NULL,
    -- Until when the teacher can answer, or the parent when the teacher made an offer.
    answer_by       DATETIME(6)  NOT NULL,
    answered_at     DATETIME(6)  NULL,
    closed_at       DATETIME(6)  NULL,
    decline_reason  VARCHAR(20)  NULL,
    message         VARCHAR(500) NULL,
    suggested_group_id VARCHAR(36) NULL,
    first_date      DATE         NULL,
    last_date       DATE         NULL,
    created_at      DATETIME(6)  NOT NULL,
    updated_at      DATETIME(6)  NOT NULL,
    created_by      VARCHAR(36)  NULL,
    updated_by      VARCHAR(36)  NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_bookings_teacher FOREIGN KEY (teacher_id) REFERENCES users (id),
    CONSTRAINT fk_bookings_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_bookings_child FOREIGN KEY (child_id) REFERENCES children (id),
    CONSTRAINT fk_bookings_season FOREIGN KEY (season_id) REFERENCES seasons (id),
    CONSTRAINT fk_bookings_group FOREIGN KEY (group_id) REFERENCES teaching_groups (id),
    CONSTRAINT fk_bookings_asked_group FOREIGN KEY (asked_group_id) REFERENCES teaching_groups (id),
    CONSTRAINT fk_bookings_suggested_group FOREIGN KEY (suggested_group_id) REFERENCES teaching_groups (id),
    CONSTRAINT fk_bookings_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT fk_bookings_updated_by FOREIGN KEY (updated_by) REFERENCES users (id)
);

-- The times that the parent asked for.
CREATE TABLE booking_slots (
    booking_id VARCHAR(36) NOT NULL,
    slot_id    VARCHAR(36) NOT NULL,
    PRIMARY KEY (booking_id, slot_id),
    CONSTRAINT fk_booking_slots_booking FOREIGN KEY (booking_id) REFERENCES bookings (id),
    CONSTRAINT fk_booking_slots_slot FOREIGN KEY (slot_id) REFERENCES group_slots (id)
);

-- What a parent has to pay a teacher for a part of a booking.
CREATE TABLE payments (
    id              VARCHAR(36)  NOT NULL,
    booking_id      VARCHAR(36)  NOT NULL,
    teacher_id      VARCHAR(36)  NOT NULL,
    user_id         VARCHAR(36)  NOT NULL,
    child_id        VARCHAR(36)  NULL,
    student_name    VARCHAR(160) NOT NULL,
    group_id        VARCHAR(36)  NOT NULL,
    -- Its place among the payments of the booking.
    number          INT          NOT NULL,
    sessions        INT          NOT NULL,
    -- Sessions the student missed before, which are taken off.
    missed          INT          NOT NULL DEFAULT 0,
    price           INT          NOT NULL,
    -- (sessions - missed) x price
    amount          INT          NOT NULL,
    first_date      DATE         NOT NULL,
    last_date       DATE         NOT NULL,
    due_date        DATE         NOT NULL,
    -- When the teacher gave more time.
    extended_until  DATE         NULL,
    status          VARCHAR(20)  NOT NULL,
    method          VARCHAR(20)  NOT NULL,
    paid_at         DATETIME(6)  NULL,
    marked_by       VARCHAR(36)  NULL,
    created_at      DATETIME(6)  NOT NULL,
    updated_at      DATETIME(6)  NOT NULL,
    created_by      VARCHAR(36)  NULL,
    updated_by      VARCHAR(36)  NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_payments_booking FOREIGN KEY (booking_id) REFERENCES bookings (id),
    CONSTRAINT fk_payments_teacher FOREIGN KEY (teacher_id) REFERENCES users (id),
    CONSTRAINT fk_payments_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_payments_child FOREIGN KEY (child_id) REFERENCES children (id),
    CONSTRAINT fk_payments_group FOREIGN KEY (group_id) REFERENCES teaching_groups (id),
    CONSTRAINT fk_payments_marked_by FOREIGN KEY (marked_by) REFERENCES users (id),
    CONSTRAINT fk_payments_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT fk_payments_updated_by FOREIGN KEY (updated_by) REFERENCES users (id)
);

-- What a teacher has to give back.
CREATE TABLE refunds (
    id              VARCHAR(36)  NOT NULL,
    booking_id      VARCHAR(36)  NOT NULL,
    teacher_id      VARCHAR(36)  NOT NULL,
    user_id         VARCHAR(36)  NOT NULL,
    child_id        VARCHAR(36)  NULL,
    student_name    VARCHAR(160) NOT NULL,
    sessions        INT          NOT NULL,
    amount          INT          NOT NULL,
    status          VARCHAR(20)  NOT NULL,
    method          VARCHAR(20)  NULL,
    refunded_at     DATETIME(6)  NULL,
    created_at      DATETIME(6)  NOT NULL,
    updated_at      DATETIME(6)  NOT NULL,
    created_by      VARCHAR(36)  NULL,
    updated_by      VARCHAR(36)  NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_refunds_booking FOREIGN KEY (booking_id) REFERENCES bookings (id),
    CONSTRAINT fk_refunds_teacher FOREIGN KEY (teacher_id) REFERENCES users (id),
    CONSTRAINT fk_refunds_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_refunds_child FOREIGN KEY (child_id) REFERENCES children (id),
    CONSTRAINT fk_refunds_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT fk_refunds_updated_by FOREIGN KEY (updated_by) REFERENCES users (id)
);

INSERT INTO role_permissions (role_id, permission) SELECT id, 'BOOKING_READ' FROM roles WHERE name = 'ADMIN';
INSERT INTO role_permissions (role_id, permission) SELECT id, 'MY_BOOKINGS_READ' FROM roles WHERE name = 'USER';
INSERT INTO role_permissions (role_id, permission) SELECT id, 'MY_BOOKINGS_UPDATE' FROM roles WHERE name = 'USER';
INSERT INTO role_permissions (role_id, permission) SELECT id, 'MY_EARNINGS_READ' FROM roles WHERE name = 'TEACHER';
INSERT INTO role_permissions (role_id, permission) SELECT id, 'MY_EARNINGS_UPDATE' FROM roles WHERE name = 'TEACHER';
