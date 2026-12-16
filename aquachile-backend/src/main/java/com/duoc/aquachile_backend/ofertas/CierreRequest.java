package com.duoc.aquachile_backend.ofertas;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Cierre de una oferta: motivo obligatorio y un comentario opcional. */
public record CierreRequest(
        @NotNull(message = "Indica el motivo del cierre")
        MotivoCierre motivo,
        @Size(max = 300, message = "El comentario no puede superar los 300 caracteres")
        String comentario) {
}
