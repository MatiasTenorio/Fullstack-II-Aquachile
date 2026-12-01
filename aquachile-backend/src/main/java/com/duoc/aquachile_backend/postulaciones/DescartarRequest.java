package com.duoc.aquachile_backend.postulaciones;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Descartar una postulacion siempre lo decide una persona, con un motivo. */
public record DescartarRequest(
        @NotBlank(message = "Indica el motivo del descarte")
        @Size(max = 500, message = "El motivo no puede superar los 500 caracteres")
        String motivo) {
}
