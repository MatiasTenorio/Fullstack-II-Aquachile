package com.duoc.aquachile_backend.postulaciones;

/** Filtros del listado de postulaciones; busqueda coincide con el nombre o el correo del candidato. */
public record PostulacionFiltro(String busqueda, Long ofertaId, EstadoPostulacion estado) {
}
