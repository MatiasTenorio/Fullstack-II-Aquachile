package com.duoc.aquachile_backend.solicitud;

import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Plazo de atencion de una solicitud: debe cerrarse dentro de DIAS dias corridos desde que se creo.
 * Una solicitud abierta (pendiente, en proceso o en pausa) con el plazo vencido esta atrasada.
 */
public final class Plazos {

    public static final int DIAS = 10;
    public static final ZoneId ZONA = ZoneId.of("America/Santiago");

    private Plazos() {
    }

    public static LocalDate plazo(Solicitud s) {
        return s.getFechaSolicitud() == null ? null : s.getFechaSolicitud().plusDays(DIAS);
    }

    public static boolean atrasada(Solicitud s) {
        LocalDate plazo = plazo(s);
        return plazo != null && !s.getEstado().esTerminal() && LocalDate.now(ZONA).isAfter(plazo);
    }

    public static long diasDeAtraso(Solicitud s) {
        return atrasada(s) ? java.time.temporal.ChronoUnit.DAYS.between(plazo(s), LocalDate.now(ZONA)) : 0;
    }
}
