-- Bono contribución: se registra al confirmar la solicitud del lente (la asignación del marco), en
-- la sede. Una por asignación; las asignaciones anteriores quedan sin bono. O se cobró (importe y
-- medio) o se eximió (motivo), nunca las dos cosas.
CREATE TABLE contributions (
    id                    BIGSERIAL PRIMARY KEY,
    assignment_id         BIGINT NOT NULL UNIQUE REFERENCES assignments (id),
    amount                NUMERIC(12, 2),
    payment_method        VARCHAR(20),
    is_exempt             BOOLEAN NOT NULL DEFAULT FALSE,
    exemption_reason      VARCHAR(255),
    registered_at         TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    registered_by_user_id BIGINT REFERENCES users (id),
    CONSTRAINT contributions_payment_method_check CHECK (payment_method IN ('CASH', 'TRANSFER')),
    CONSTRAINT contributions_paid_or_exempt_check CHECK (
        (is_exempt AND amount IS NULL AND payment_method IS NULL AND exemption_reason IS NOT NULL)
        OR (NOT is_exempt AND amount > 0 AND amount IS NOT NULL AND payment_method IS NOT NULL
            AND exemption_reason IS NULL))
);

CREATE INDEX idx_contributions_registered_at ON contributions (registered_at);
