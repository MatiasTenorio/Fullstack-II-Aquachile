-- Los analisis de CV con IA ya no se guardan: se muestran en pantalla y la decision sigue siendo
-- de una persona (crear la solicitud o descartar la postulacion). Se elimina la tabla de V15.
-- (V15 no se borra: las bases donde ya se aplico la tienen registrada en flyway_schema_history.)
DROP TABLE IF EXISTS analisis_ia;
