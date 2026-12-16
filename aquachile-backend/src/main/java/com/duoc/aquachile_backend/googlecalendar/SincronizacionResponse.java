package com.duoc.aquachile_backend.googlecalendar;

/**
 * Resultado de sincronizar el calendario con Google Calendar:
 * copiadas/pendientes = entrevistas de AquaChile que se copiaron (o no se pudieron copiar) a Google;
 * canceladas/reprogramadas = entrevistas que cambiaron porque las borraron o movieron desde Google.
 */
public record SincronizacionResponse(int copiadas, int pendientes, int canceladas, int reprogramadas) {

    public SincronizacionResponse(int copiadas, int pendientes) {
        this(copiadas, pendientes, 0, 0);
    }
}
