-- Our accounts at Google Play and the App Store, managed in the dashboard. Those that the code knows are added at startup, switched off.
CREATE TABLE store_accounts (
    id              VARCHAR(36)   NOT NULL,
    type            VARCHAR(30)   NOT NULL,
    settings        VARCHAR(6000) NOT NULL,
    -- Encrypted.
    secrets         VARCHAR(8000) NOT NULL,
    active          BOOLEAN       NOT NULL DEFAULT FALSE,
    -- Whether purchases without real money count.
    allows_tests    BOOLEAN       NOT NULL DEFAULT FALSE,
    last_used_at    DATETIME(6)   NULL,
    last_failed_at  DATETIME(6)   NULL,
    last_error      VARCHAR(300)  NULL,
    created_at      DATETIME(6)   NOT NULL,
    updated_at      DATETIME(6)   NOT NULL,
    created_by      VARCHAR(36)   NULL,
    updated_by      VARCHAR(36)   NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_store_accounts_type UNIQUE (type),
    CONSTRAINT fk_store_accounts_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT fk_store_accounts_updated_by FOREIGN KEY (updated_by) REFERENCES users (id)
);

-- What teachers bought in the stores: a season once, or a month that renews by itself.
CREATE TABLE store_purchases (
    id              VARCHAR(36)   NOT NULL,
    teacher_id      VARCHAR(36)   NOT NULL,
    store           VARCHAR(30)   NOT NULL,
    -- How the store calls it. It stays the same when a month renews.
    purchase_key    VARCHAR(500)  NOT NULL,
    product_id      VARCHAR(100)  NOT NULL,
    plan            VARCHAR(20)   NOT NULL,
    period          VARCHAR(20)   NOT NULL,
    status          VARCHAR(20)   NOT NULL,
    renews          BOOLEAN       NOT NULL DEFAULT FALSE,
    expires_at      DATETIME(6)   NULL,
    is_test         BOOLEAN       NOT NULL DEFAULT FALSE,
    -- Whether we told the store that the teacher got it. Google gives the money back after 3 days without that.
    finished        BOOLEAN       NOT NULL DEFAULT FALSE,
    -- The plan it started. Null when it is not paid, or could not be started.
    teacher_plan_id VARCHAR(36)   NULL,
    -- It was paid, but an admin has to decide what to do with it.
    needs_review    BOOLEAN       NOT NULL DEFAULT FALSE,
    checked_at      DATETIME(6)   NOT NULL,
    created_at      DATETIME(6)   NOT NULL,
    updated_at      DATETIME(6)   NOT NULL,
    created_by      VARCHAR(36)   NULL,
    updated_by      VARCHAR(36)   NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_store_purchases_key UNIQUE (store, purchase_key),
    CONSTRAINT fk_store_purchases_teacher FOREIGN KEY (teacher_id) REFERENCES users (id),
    CONSTRAINT fk_store_purchases_teacher_plan FOREIGN KEY (teacher_plan_id) REFERENCES teacher_plans (id),
    CONSTRAINT fk_store_purchases_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT fk_store_purchases_updated_by FOREIGN KEY (updated_by) REFERENCES users (id)
);

-- Each time that a store took money.
CREATE TABLE store_payments (
    id              VARCHAR(36)   NOT NULL,
    purchase_id     VARCHAR(36)   NOT NULL,
    teacher_id      VARCHAR(36)   NOT NULL,
    store           VARCHAR(30)   NOT NULL,
    order_id        VARCHAR(100)  NOT NULL,
    plan            VARCHAR(20)   NOT NULL,
    period          VARCHAR(20)   NOT NULL,
    -- Null when the store does not tell.
    amount          DECIMAL(12,2) NULL,
    currency        VARCHAR(3)    NULL,
    paid_at         DATETIME(6)   NOT NULL,
    refunded_at     DATETIME(6)   NULL,
    created_at      DATETIME(6)   NOT NULL,
    updated_at      DATETIME(6)   NOT NULL,
    created_by      VARCHAR(36)   NULL,
    updated_by      VARCHAR(36)   NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_store_payments_order UNIQUE (store, order_id),
    CONSTRAINT fk_store_payments_purchase FOREIGN KEY (purchase_id) REFERENCES store_purchases (id),
    CONSTRAINT fk_store_payments_teacher FOREIGN KEY (teacher_id) REFERENCES users (id),
    CONSTRAINT fk_store_payments_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT fk_store_payments_updated_by FOREIGN KEY (updated_by) REFERENCES users (id)
);
