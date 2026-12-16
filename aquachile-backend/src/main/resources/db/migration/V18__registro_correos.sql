-- Registro de los correos que el sistema intenta enviar (Resend): a quien iban, a quien se entregaron
-- (en modo demostracion se redirigen a la cuenta de Resend), el resultado y el error si lo hubo.
-- No se guarda el contenido del correo.
CREATE TABLE correos_enviados (
    id           BIGSERIAL PRIMARY KEY,
    tipo         VARCHAR(40)  NOT NULL,
    destinatario VARCHAR(200) NOT NULL,
    entregado_a  VARCHAR(200),
    asunto       VARCHAR(300) NOT NULL,
    estado       VARCHAR(20)  NOT NULL,
    detalle      VARCHAR(500),
    proveedor    VARCHAR(30)  NOT NULL,
    enviado_en   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_correos_enviados_fecha ON correos_enviados (enviado_en DESC);
