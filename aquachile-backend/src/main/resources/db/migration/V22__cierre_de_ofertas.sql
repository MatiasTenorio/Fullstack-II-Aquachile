-- Ofertas: fecha limite para postular y cierre del proceso (por falta de cupos o decision administrativa).
ALTER TABLE ofertas ADD COLUMN fecha_cierre DATE;
ALTER TABLE ofertas ADD COLUMN motivo_cierre VARCHAR(30);
ALTER TABLE ofertas ADD COLUMN comentario_cierre VARCHAR(300);
ALTER TABLE ofertas ADD COLUMN cerrada_en TIMESTAMPTZ;

ALTER TABLE ofertas DROP CONSTRAINT chk_ofertas_estado;
ALTER TABLE ofertas ADD CONSTRAINT chk_ofertas_estado CHECK (estado IN ('BORRADOR', 'PUBLICADA', 'DESPUBLICADA', 'CERRADA'));
