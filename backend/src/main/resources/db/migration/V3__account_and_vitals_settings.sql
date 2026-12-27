-- Preferencias por usuario: recordatorios de medición y objetivos indicados por el médico.
ALTER TABLE users
    ADD COLUMN bp_reminder_time          TIME,
    ADD COLUMN glucose_reminder_time     TIME,
    ADD COLUMN target_systolic           SMALLINT CHECK (target_systolic BETWEEN 70 AND 250),
    ADD COLUMN target_diastolic          SMALLINT CHECK (target_diastolic BETWEEN 40 AND 150),
    ADD COLUMN target_glucose_fasting    SMALLINT CHECK (target_glucose_fasting BETWEEN 50 AND 400),
    ADD COLUMN target_glucose_after_meal SMALLINT CHECK (target_glucose_after_meal BETWEEN 50 AND 400),
    -- Los JWT emitidos antes de esta fecha dejan de valer (cambio de contraseña)
    ADD COLUMN credentials_changed_at    TIMESTAMPTZ;

-- Recuperación de contraseña: código de un solo uso enviado al Telegram vinculado.
CREATE TABLE password_reset_codes (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    code_hash  VARCHAR(100) NOT NULL,
    expires_at TIMESTAMPTZ  NOT NULL,
    attempts   INT          NOT NULL DEFAULT 0,
    used       BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ  NOT NULL
);
CREATE INDEX idx_reset_user ON password_reset_codes (user_id, created_at DESC);
