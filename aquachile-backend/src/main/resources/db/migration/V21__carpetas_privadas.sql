-- Carpeta privada por postulacion: se crea automaticamente al postular, con el nombre del postulante y
-- un codigo unico, asociada a la oferta y a la postulacion. Guarda el CV, el informe psicolaboral y las
-- anotaciones o transcripcion de la entrevista. Los procesos anteriores conservan sus archivos donde estaban.
CREATE TABLE carpetas (
    id           BIGSERIAL PRIMARY KEY,
    codigo       VARCHAR(20)  NOT NULL UNIQUE,
    nombre       VARCHAR(200) NOT NULL,
    almacen_id   VARCHAR(200) NOT NULL,
    candidato_id BIGINT       NOT NULL REFERENCES candidatos (id),
    oferta_id    BIGINT       REFERENCES ofertas (id),
    creada_en    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

ALTER TABLE postulaciones ADD COLUMN carpeta_id BIGINT REFERENCES carpetas (id);
ALTER TABLE solicitudes ADD COLUMN carpeta_id BIGINT REFERENCES carpetas (id);

-- Anotaciones o transcripcion de la entrevista y la constancia de que el candidato lo autorizo
ALTER TABLE solicitudes ADD COLUMN anotaciones_drive_file_id VARCHAR(255);
ALTER TABLE solicitudes ADD COLUMN anotaciones_nombre_archivo VARCHAR(160);
ALTER TABLE solicitudes ADD COLUMN anotaciones_autorizadas_en TIMESTAMPTZ;
ALTER TABLE solicitudes ADD COLUMN anotaciones_autorizadas_por VARCHAR(120);
