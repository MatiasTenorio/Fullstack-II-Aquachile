package com.duoc.aquachile_backend.solicitud;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ObservacionRequest(
        @NotBlank(message = "Escribe la observación")
        @Size(max = 1000, message = "La observación no puede superar los 1000 caracteres")
        String texto) {
}
