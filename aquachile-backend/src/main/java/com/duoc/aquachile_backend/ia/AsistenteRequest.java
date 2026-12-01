package com.duoc.aquachile_backend.ia;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Conversacion con el asistente: los ultimos mensajes, el ultimo es la pregunta nueva. */
public record AsistenteRequest(
        @NotEmpty(message = "Escribe una pregunta")
        @Size(max = 12, message = "La conversación es demasiado larga; empieza una nueva")
        List<@Valid MensajeChat> mensajes) {
}
