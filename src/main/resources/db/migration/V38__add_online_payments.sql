-- Where a teacher gets the money that parents pay online. The payment company sends it there, and we never hold it.
CREATE TABLE payout_accounts (
    id              VARCHAR(36)  NOT NULL,
    teacher_id      VARCHAR(36)  NOT NULL,
    kind            VARCHAR(20)  NOT NULL,
    holder_name     VARCHAR(160) NOT NULL,
    -- Of the wallet or bank account. Encrypted.
    number          VARCHAR(500) NOT NULL,
    ending          VARCHAR(4)   NOT NULL,
    status          VARCHAR(20)  NOT NULL,
    reject_reason   VARCHAR(500) NULL,
    -- The number that the payment company gave to the teacher.
    merchant_id     VARCHAR(20)  NULL,
    sent_at         DATETIME(6)  NOT NULL,
    checked_at      DATETIME(6)  NULL,
    -- What the teacher chose. Online also needs a checked account.
    accepts_cash    BOOLEAN      NOT NULL DEFAULT TRUE,
    accepts_online  BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      DATETIME(6)  NOT NULL,
    updated_at      DATETIME(6)  NOT NULL,
    created_by      VARCHAR(36)  NULL,
    updated_by      VARCHAR(36)  NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_payout_accounts_teacher UNIQUE (teacher_id),
    CONSTRAINT fk_payout_accounts_teacher FOREIGN KEY (teacher_id) REFERENCES users (id),
    CONSTRAINT fk_payout_accounts_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT fk_payout_accounts_updated_by FOREIGN KEY (updated_by) REFERENCES users (id)
);

ALTER TABLE bookings ADD COLUMN pay_with VARCHAR(20) NOT NULL DEFAULT 'CASH';
-- Until when the first payment must be made online. Null for cash.
ALTER TABLE bookings ADD COLUMN pay_by DATETIME(6) NULL;

-- Each time that a parent went to the page of a payment company.
CREATE TABLE online_payments (
    id              VARCHAR(36)   NOT NULL,
    payment_id      VARCHAR(36)   NOT NULL,
    teacher_id      VARCHAR(36)   NOT NULL,
    user_id         VARCHAR(36)   NOT NULL,
    child_id        VARCHAR(36)   NULL,
    student_name    VARCHAR(160)  NOT NULL,
    way             VARCHAR(20)   NOT NULL,
    -- As the payment was at that moment. It can change until the money arrives.
    sessions        INT           NOT NULL,
    missed          INT           NOT NULL,
    amount          INT           NOT NULL,
    -- To whom the payment company sends the money.
    merchant_id     VARCHAR(20)   NOT NULL,
    status          VARCHAR(20)   NOT NULL,
    gateway         VARCHAR(30)   NULL,
    -- The number of the gateway for it, which its signed answers have.
    order_id        VARCHAR(100)  NULL,
    checkout_url    VARCHAR(2000) NULL,
    expires_at      DATETIME(6)   NOT NULL,
    transaction_id  VARCHAR(100)  NULL,
    card_ending     VARCHAR(4)    NULL,
    paid_at         DATETIME(6)   NULL,
    -- The money arrived, but the payment did not need it any more.
    needs_review    BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at      DATETIME(6)  NOT NULL,
    updated_at      DATETIME(6)  NOT NULL,
    created_by      VARCHAR(36)  NULL,
    updated_by      VARCHAR(36)  NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_online_payments_order UNIQUE (gateway, order_id),
    CONSTRAINT fk_online_payments_payment FOREIGN KEY (payment_id) REFERENCES payments (id),
    CONSTRAINT fk_online_payments_teacher FOREIGN KEY (teacher_id) REFERENCES users (id),
    CONSTRAINT fk_online_payments_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_online_payments_child FOREIGN KEY (child_id) REFERENCES children (id),
    CONSTRAINT fk_online_payments_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT fk_online_payments_updated_by FOREIGN KEY (updated_by) REFERENCES users (id)
);

INSERT INTO role_permissions (role_id, permission) SELECT id, 'BOOKING_UPDATE' FROM roles WHERE name = 'ADMIN';
-- Whoever approves an account decides where money goes, so changing them is for super admins.
INSERT INTO role_permissions (role_id, permission) SELECT id, 'PAYOUT_ACCOUNT_READ' FROM roles WHERE name = 'ADMIN';
