package com.duoc.aquachile_backend.googlecalendar;

import java.time.Instant;

/**
 * Como esta en Google Calendar el evento de una entrevista: eliminado, o con su hora de inicio y fin.
 */
public record EventoGoogle(boolean eliminado, Instant inicio, Instant fin) {

    static EventoGoogle borrado() {
        return new EventoGoogle(true, null, null);
    }
}
