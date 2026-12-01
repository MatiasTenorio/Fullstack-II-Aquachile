package com.duoc.aquachile_backend.ofertas;

import java.time.Instant;

/** Oferta completa. postulaciones solo se informa en el panel interno (en el portal publico llega vacio). */
public record OfertaResponse(
        Long id,
        String cargo,
        String familiaCargo,
        String ubicacion,
        Modalidad modalidad,
        int cupos,
        String descripcion,
        String funciones,
        String requisitos,
        String beneficios,
        long sueldoMin,
        Long sueldoMax,
        EstadoOferta estado,
        Instant fechaPublicacion,
        Instant actualizadaEn,
        Long postulaciones) {

    public static OfertaResponse from(Oferta o, Long postulaciones) {
        return new OfertaResponse(o.getId(), o.getCargo(), o.getFamiliaCargo(), o.getUbicacion(), o.getModalidad(),
                o.getCupos(), o.getDescripcion(), o.getFunciones(), o.getRequisitos(), o.getBeneficios(),
                o.getSueldoMin(), o.getSueldoMax(), o.getEstado(), o.getFechaPublicacion(), o.getActualizadaEn(),
                postulaciones);
    }
}
