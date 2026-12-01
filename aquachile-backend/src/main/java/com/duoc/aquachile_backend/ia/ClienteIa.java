package com.duoc.aquachile_backend.ia;

import java.util.List;

/** Habla con el modelo de lenguaje. La implementacion real es ClienteGroq; en las pruebas se reemplaza. */
public interface ClienteIa {

    /**
     * Envia la conversacion y devuelve el texto de la respuesta.
     * Con json=true se pide al modelo que responda solo con un objeto JSON valido.
     */
    String completar(List<MensajeIa> mensajes, boolean json);

    /** Nombre del modelo que responde, para dejarlo registrado junto a cada analisis. */
    String modelo();
}
