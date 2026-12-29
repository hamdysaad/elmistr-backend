-- Replaces teacher_places, which held only the kind of place.
CREATE TABLE teaching_places (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    user_id         BIGINT       NOT NULL,
    place           VARCHAR(20)  NOT NULL,
    name            VARCHAR(150) NULL,
    address         VARCHAR(300) NULL,
    max_distance_km INT          NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_teaching_places_user_place UNIQUE (user_id, place),
    CONSTRAINT fk_teaching_places_user FOREIGN KEY (user_id) REFERENCES users (id)
);
INSERT INTO teaching_places (user_id, place) SELECT user_id, place FROM teacher_places;
DROP TABLE teacher_places;

-- Whole EGP for one session, by how much is booked at once.
CREATE TABLE teacher_prices (
    id               BIGINT      NOT NULL AUTO_INCREMENT,
    user_id          BIGINT      NOT NULL,
    grade            VARCHAR(20) NOT NULL,
    place            VARCHAR(20) NOT NULL,
    one_session      INT         NOT NULL,
    several_sessions INT         NOT NULL,
    term             INT         NOT NULL,
    full_year        INT         NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_teacher_prices_user_grade_place UNIQUE (user_id, grade, place),
    CONSTRAINT fk_teacher_prices_user FOREIGN KEY (user_id) REFERENCES users (id)
);
