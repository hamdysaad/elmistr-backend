-- Our accounts at the companies that take payments, managed in the dashboard. Those that the code knows are added at startup, switched off.
CREATE TABLE payment_gateways (
    id             VARCHAR(36)   NOT NULL,
    type           VARCHAR(30)   NOT NULL,
    settings       VARCHAR(6000) NOT NULL,
    -- Encrypted.
    secrets        VARCHAR(2000) NOT NULL,
    active         BOOLEAN       NOT NULL DEFAULT FALSE,
    sort_order     INT           NOT NULL DEFAULT 0,
    last_used_at   DATETIME(6)   NULL,
    last_failed_at DATETIME(6)   NULL,
    last_error     VARCHAR(300)  NULL,
    created_at     DATETIME(6)   NOT NULL,
    updated_at     DATETIME(6)   NOT NULL,
    created_by     VARCHAR(36)   NULL,
    updated_by     VARCHAR(36)   NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_payment_gateways_type UNIQUE (type),
    CONSTRAINT fk_payment_gateways_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT fk_payment_gateways_updated_by FOREIGN KEY (updated_by) REFERENCES users (id)
);

-- What teachers pay, or tried to pay, for their plans.
CREATE TABLE plan_payments (
    id              VARCHAR(36)   NOT NULL,
    teacher_id      VARCHAR(36)   NOT NULL,
    plan            VARCHAR(20)   NOT NULL,
    period          VARCHAR(20)   NOT NULL,
    method          VARCHAR(20)   NOT NULL,
    -- In EGP. Less than the price when moving to a bigger plan.
    amount          INT           NOT NULL,
    status          VARCHAR(20)   NOT NULL,
    gateway         VARCHAR(30)   NULL,
    -- The number of the gateway for it, which its signed answers have.
    order_id        VARCHAR(100)  NULL,
    checkout_url    VARCHAR(2000) NULL,
    pay_before      DATETIME(6)   NOT NULL,
    transaction_id  VARCHAR(100)  NULL,
    card_ending     VARCHAR(4)    NULL,
    paid_at         DATETIME(6)   NULL,
    -- The plan it started. Null when it is not paid, or the plan could not be started.
    teacher_plan_id VARCHAR(36)   NULL,
    -- The money arrived, but an admin has to decide what to do with it.
    needs_review    BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at      DATETIME(6)   NOT NULL,
    updated_at      DATETIME(6)   NOT NULL,
    created_by      VARCHAR(36)   NULL,
    updated_by      VARCHAR(36)   NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_plan_payments_order UNIQUE (gateway, order_id),
    CONSTRAINT fk_plan_payments_teacher FOREIGN KEY (teacher_id) REFERENCES users (id),
    CONSTRAINT fk_plan_payments_teacher_plan FOREIGN KEY (teacher_plan_id) REFERENCES teacher_plans (id),
    CONSTRAINT fk_plan_payments_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT fk_plan_payments_updated_by FOREIGN KEY (updated_by) REFERENCES users (id)
);

-- Admins only look. Whoever changes the keys decides where the money goes, so that is for super admins.
INSERT INTO role_permissions (role_id, permission) SELECT id, 'PAYMENT_GATEWAY_READ' FROM roles WHERE name = 'ADMIN';
