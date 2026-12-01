package com.duoc.aquachile_backend.postulaciones;

import com.duoc.aquachile_backend.candidatos.CandidatoResponse;
import com.duoc.aquachile_backend.ofertas.OfertaResponse;
import com.duoc.aquachile_backend.solicitud.EstadoSolicitud;
import java.time.Instant;

/** Detalle de una postulacion para el analista. postulacionesDelCandidato incluye esta. */
public record PostulacionResponse(
        Long id,
        CandidatoResponse candidato,
        OfertaResponse oferta,
        EstadoPostulacion estado,
        String cvNombreArchivo,
        Long solicitudId,
        EstadoSolicitud solicitudEstado,
        String motivoDescarte,
        Instant creadaEn,
        long postulacionesDelCandidato) {

    public static PostulacionResponse from(Postulacion p, long postulacionesDelCandidato) {
        return new PostulacionResponse(p.getId(), CandidatoResponse.from(p.getCandidato()),
                OfertaResponse.from(p.getOferta(), null), p.getEstado(), p.getCvNombreArchivo(),
                p.getSolicitud() != null ? p.getSolicitud().getId() : null,
                p.getSolicitud() != null ? p.getSolicitud().getEstado() : null,
                p.getMotivoDescarte(), p.getCreadaEn(), postulacionesDelCandidato);
    }
}
