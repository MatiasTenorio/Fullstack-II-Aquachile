package com.duoc.aquachile_backend.ia;

/** Un mensaje de la conversacion con el modelo. rol: "system", "user" o "assistant". */
public record MensajeIa(String role, String content) {

    public static MensajeIa sistema(String texto) {
        return new MensajeIa("system", texto);
    }

    public static MensajeIa usuario(String texto) {
        return new MensajeIa("user", texto);
    }

    public static MensajeIa asistente(String texto) {
        return new MensajeIa("assistant", texto);
    }
}
