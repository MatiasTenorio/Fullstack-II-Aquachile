package com.duoc.aquachile_backend.entrevista;

import java.time.Instant;

public record EntrevistaResponse(
        Long id,
        Instant inicio,
        Instant fin,
        Modalidad modalidad,
        String ubicacion,
        EstadoEntrevista estado,
        boolean enGoogleCalendar,
        String googleEventId,
        String meetUrl,
        java.util.List<String> invitados) {

    public static EntrevistaResponse from(Entrevista e) {
        return new EntrevistaResponse(e.getId(), e.getInicio(), e.getFin(), e.getModalidad(), e.getUbicacion(),
                e.getEstado(), e.getGoogleEventId() != null, e.getGoogleEventId(), e.getMeetUrl(), invitados(e));
    }

    static java.util.List<String> invitados(Entrevista e) {
        return e.getInvitados() == null ? java.util.List.of() : java.util.List.of(e.getInvitados().split(","));
    }
}
