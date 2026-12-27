CREATE TABLE users (
    id               BIGSERIAL PRIMARY KEY,
    email            VARCHAR(255) NOT NULL UNIQUE,
    password_hash    VARCHAR(255) NOT NULL,
    name             VARCHAR(100) NOT NULL,
    telegram_chat_id BIGINT UNIQUE,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE diet_entries (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    entry_date  DATE         NOT NULL,
    meal_type   VARCHAR(20)  NOT NULL,
    description VARCHAR(500) NOT NULL,
    completed   BOOLEAN      NOT NULL DEFAULT FALSE
);
CREATE INDEX idx_diet_user_date ON diet_entries (user_id, entry_date);

CREATE TABLE medical_studies (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    study_date DATE         NOT NULL,
    study_time TIME         NOT NULL,
    name       VARCHAR(150) NOT NULL,
    notes      VARCHAR(500),
    completed  BOOLEAN      NOT NULL DEFAULT FALSE
);
CREATE INDEX idx_study_user_date ON medical_studies (user_id, study_date);

CREATE TABLE doctor_appointments (
    id               BIGSERIAL PRIMARY KEY,
    user_id          BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    appointment_date DATE         NOT NULL,
    appointment_time TIME         NOT NULL,
    doctor           VARCHAR(150) NOT NULL,
    specialty        VARCHAR(100),
    location         VARCHAR(255),
    notes            VARCHAR(500),
    completed        BOOLEAN      NOT NULL DEFAULT FALSE
);
CREATE INDEX idx_appointment_user_date ON doctor_appointments (user_id, appointment_date);

CREATE TABLE medications (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name       VARCHAR(150) NOT NULL,
    dose       VARCHAR(100) NOT NULL,
    start_date DATE         NOT NULL,
    end_date   DATE,
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    notes      VARCHAR(500)
);
CREATE INDEX idx_medication_user ON medications (user_id);

CREATE TABLE medication_times (
    medication_id BIGINT NOT NULL REFERENCES medications (id) ON DELETE CASCADE,
    dose_time     TIME   NOT NULL,
    PRIMARY KEY (medication_id, dose_time)
);

CREATE TABLE medication_logs (
    id             BIGSERIAL PRIMARY KEY,
    medication_id  BIGINT  NOT NULL REFERENCES medications (id) ON DELETE CASCADE,
    log_date       DATE    NOT NULL,
    scheduled_time TIME    NOT NULL,
    taken          BOOLEAN NOT NULL DEFAULT FALSE,
    taken_at       TIMESTAMPTZ,
    CONSTRAINT uq_medication_log UNIQUE (medication_id, log_date, scheduled_time)
);

CREATE TABLE notification_logs (
    id            BIGSERIAL PRIMARY KEY,
    user_id       BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type          VARCHAR(20) NOT NULL,
    reference_id  BIGINT      NOT NULL,
    scheduled_for TIMESTAMP   NOT NULL,
    sent          BOOLEAN     NOT NULL DEFAULT FALSE,
    sent_at       TIMESTAMPTZ,
    attempts      INT         NOT NULL DEFAULT 0,
    last_error    VARCHAR(500),
    CONSTRAINT uq_notification UNIQUE (type, reference_id, scheduled_for)
);

CREATE TABLE telegram_link_codes (
    id         BIGSERIAL PRIMARY KEY,
    code       VARCHAR(12) NOT NULL UNIQUE,
    chat_id    BIGINT      NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    used       BOOLEAN     NOT NULL DEFAULT FALSE
);
