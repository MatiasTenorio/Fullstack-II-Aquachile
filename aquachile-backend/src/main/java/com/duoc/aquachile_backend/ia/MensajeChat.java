package com.duoc.aquachile_backend.ia;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Un mensaje del chat del asistente tal como lo envia el navegador. */
public record MensajeChat(
        @NotBlank @Pattern(regexp = "usuario|asistente", message = "Rol de mensaje no válido")
        String rol,
        @NotBlank(message = "Escribe una pregunta")
        @Size(max = 1500, message = "La pregunta no puede superar los 1500 caracteres")
        String texto) {
}
