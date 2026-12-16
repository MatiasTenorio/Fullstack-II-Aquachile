-- Reserva completa de cada entrevista en la base de datos: google_event_id (identificador del evento),
-- inicio/fin (fecha), estado y ahora el enlace de Google Meet y los participantes adicionales invitados
-- (correos separados por coma; el candidato siempre se invita).
ALTER TABLE entrevistas ADD COLUMN meet_url VARCHAR(300);
ALTER TABLE entrevistas ADD COLUMN invitados VARCHAR(1000);
