package com.duoc.aquachile_backend.ofertas;

/** Filtros de ofertas, todos opcionales. busqueda coincide con cargo, ubicacion o descripcion. */
public record OfertaFiltro(String busqueda, String familiaCargo, Modalidad modalidad, EstadoOferta estado,
                           String ubicacion) {

    public OfertaFiltro(String busqueda, String familiaCargo, Modalidad modalidad, EstadoOferta estado) {
        this(busqueda, familiaCargo, modalidad, estado, null);
    }
}
