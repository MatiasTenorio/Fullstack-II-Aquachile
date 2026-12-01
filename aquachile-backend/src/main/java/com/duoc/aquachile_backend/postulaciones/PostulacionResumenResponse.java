package com.duoc.aquachile_backend.postulaciones;

import java.time.Instant;

/** Fila del listado de postulaciones del analista. */
public record PostulacionResumenResponse(
        Long id,
        Long candidatoId,
        String candidatoNombre,
        String candidatoCorreo,
        Long ofertaId,
        String ofertaCargo,
        EstadoPostulacion estado,
        Long solicitudId,
        Instant creadaEn) {

    public static PostulacionResumenResponse from(Postulacion p) {
        return new PostulacionResumenResponse(p.getId(), p.getCandidato().getId(), p.getCandidato().getNombre(),
                p.getCandidato().getCorreo(), p.getOferta().getId(), p.getOferta().getCargo(), p.getEstado(),
                p.getSolicitud() != null ? p.getSolicitud().getId() : null, p.getCreadaEn());
    }
}
