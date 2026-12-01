-- Analisis de CV hechos con IA (Groq). La IA solo orienta: cada analisis queda pendiente
-- de revision hasta que una persona registra si esta de acuerdo o no y por que.
CREATE TABLE analisis_ia (
    id                 BIGSERIAL PRIMARY KEY,
    postulacion_id     BIGINT REFERENCES postulaciones (id) ON DELETE CASCADE,
    solicitud_id       BIGINT REFERENCES solicitudes (id) ON DELETE CASCADE,
    resultado          TEXT         NOT NULL,
    puntaje            INTEGER      NOT NULL CHECK (puntaje BETWEEN 0 AND 100),
    modelo             VARCHAR(100) NOT NULL,
    caracteres_enviados INTEGER     NOT NULL,
    datos_ocultados    INTEGER      NOT NULL,
    generado_por_id    BIGINT       NOT NULL REFERENCES usuarios (id),
    generado_en        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    revisado_por_id    BIGINT REFERENCES usuarios (id),
    revisado_en        TIMESTAMPTZ,
    conclusion_revision VARCHAR(20) CHECK (conclusion_revision IN ('DE_ACUERDO', 'CON_DIFERENCIAS')),
    comentario_revision VARCHAR(500),
    CONSTRAINT analisis_ia_un_destino CHECK ((postulacion_id IS NULL) <> (solicitud_id IS NULL))
);

CREATE INDEX analisis_ia_postulacion_idx ON analisis_ia (postulacion_id, generado_en DESC);
CREATE INDEX analisis_ia_solicitud_idx ON analisis_ia (solicitud_id, generado_en DESC);
