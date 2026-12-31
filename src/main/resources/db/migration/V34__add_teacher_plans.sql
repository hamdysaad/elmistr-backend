-- How many students a teacher can have in their own groups. Center groups are not counted.
CREATE TABLE plans (
    id            VARCHAR(36) NOT NULL,
    code          VARCHAR(20) NOT NULL,
    -- Null when there is no limit.
    max_students  INT         NULL,
    monthly_price INT         NOT NULL,
    season_price  INT         NOT NULL,
    created_at    DATETIME(6) NOT NULL,
    updated_at    DATETIME(6) NOT NULL,
    created_by    VARCHAR(36) NULL,
    updated_by    VARCHAR(36) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_plans_code UNIQUE (code),
    CONSTRAINT fk_plans_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT fk_plans_updated_by FOREIGN KEY (updated_by) REFERENCES users (id)
);
INSERT INTO plans (id, code, max_students, monthly_price, season_price, created_at, updated_at) VALUES
    ('01a2c900-0000-7000-8000-000000000001', 'FREE', 20, 0, 0, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6)),
    ('01a2c900-0000-7000-8000-000000000002', 'START', 60, 149, 1190, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6)),
    ('01a2c900-0000-7000-8000-000000000003', 'PLUS', 150, 249, 1990, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6)),
    ('01a2c900-0000-7000-8000-000000000004', 'PRO', 300, 449, 3590, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6)),
    ('01a2c900-0000-7000-8000-000000000005', 'MAX', NULL, 799, 6390, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6));

-- One row. The limits are off until an admin turns them on, because the app cannot show the plans yet.
CREATE TABLE plan_settings (
    id         VARCHAR(36) NOT NULL,
    limits_on  BOOLEAN     NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    created_by VARCHAR(36) NULL,
    updated_by VARCHAR(36) NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_plan_settings_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT fk_plan_settings_updated_by FOREIGN KEY (updated_by) REFERENCES users (id)
);
INSERT INTO plan_settings (id, limits_on, created_at, updated_at) VALUES
    ('01a2c900-0000-7000-8000-000000000011', FALSE, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6));

-- A teacher without a current one is on the free plan. Old ones stay as the history.
CREATE TABLE teacher_plans (
    id         VARCHAR(36) NOT NULL,
    teacher_id VARCHAR(36) NOT NULL,
    plan       VARCHAR(20) NOT NULL,
    period     VARCHAR(20) NOT NULL,
    -- That of the day it was given.
    price      INT         NOT NULL,
    start_date DATE        NOT NULL,
    end_date   DATE        NOT NULL,
    stopped_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    created_by VARCHAR(36) NULL,
    updated_by VARCHAR(36) NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_teacher_plans_teacher FOREIGN KEY (teacher_id) REFERENCES users (id),
    CONSTRAINT fk_teacher_plans_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT fk_teacher_plans_updated_by FOREIGN KEY (updated_by) REFERENCES users (id)
);

-- Which groups stay open after a plan has ended. It only matters while the teacher has more students than the plan allows.
ALTER TABLE teaching_groups ADD COLUMN kept BOOLEAN NOT NULL DEFAULT TRUE;

INSERT INTO role_permissions (role_id, permission) SELECT id, 'PLAN_READ' FROM roles WHERE name = 'ADMIN';
INSERT INTO role_permissions (role_id, permission) SELECT id, 'PLAN_UPDATE' FROM roles WHERE name = 'ADMIN';
