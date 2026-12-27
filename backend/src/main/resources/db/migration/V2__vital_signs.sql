-- Signos vitales: presión arterial y glucosa, con fecha y hora completas para el seguimiento histórico.

CREATE TABLE blood_pressure_readings (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    systolic    SMALLINT     NOT NULL CHECK (systolic BETWEEN 40 AND 300),
    diastolic   SMALLINT     NOT NULL CHECK (diastolic BETWEEN 20 AND 200),
    measured_at TIMESTAMP    NOT NULL,
    notes       VARCHAR(255),
    CHECK (systolic > diastolic)
);
CREATE INDEX idx_bp_user_measured ON blood_pressure_readings (user_id, measured_at DESC);

CREATE TABLE glucose_readings (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    value_mg_dl SMALLINT     NOT NULL CHECK (value_mg_dl BETWEEN 10 AND 1000),
    measured_at TIMESTAMP    NOT NULL,
    moment      VARCHAR(20),
    notes       VARCHAR(255)
);
CREATE INDEX idx_glucose_user_measured ON glucose_readings (user_id, measured_at DESC);
