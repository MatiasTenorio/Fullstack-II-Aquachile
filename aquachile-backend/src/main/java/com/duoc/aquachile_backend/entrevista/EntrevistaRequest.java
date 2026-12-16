package com.duoc.aquachile_backend.entrevista;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Email;
import java.time.Instant;
import java.util.List;

/** Datos para agendar o reprogramar una entrevista. */
public record EntrevistaRequest(
        @NotNull(message = "Indica la fecha y hora de la entrevista")
        Instant inicio,

        @NotNull(message = "Indica la duracion de la entrevista")
        @Min(value = 15, message = "La entrevista debe durar al menos 15 minutos")
        @Max(value = 240, message = "La entrevista no puede durar mas de 4 horas")
        Integer duracionMinutos,

        @NotNull(message = "Indica la modalidad de la entrevista")
        Modalidad modalidad,

        @Size(max = 300, message = "El enlace o lugar no puede superar los 300 caracteres")
        String ubicacion,
        /** Participantes adicionales (correos) que recibiran la invitacion de Google Calendar. */
        @Size(max = 5, message = "Puedes invitar como maximo a 5 participantes adicionales")
        List<@Email(message = "Uno de los participantes no tiene un correo valido") String> invitados) {

    /** Compatibilidad: agendar sin participantes adicionales. */
    public EntrevistaRequest(Instant inicio, Integer duracionMinutos, Modalidad modalidad, String ubicacion) {
        this(inicio, duracionMinutos, modalidad, ubicacion, null);
    }
}
