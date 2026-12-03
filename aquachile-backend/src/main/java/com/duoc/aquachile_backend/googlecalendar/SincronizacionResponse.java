package com.duoc.aquachile_backend.googlecalendar;

/** Resultado de copiar a Google Calendar las entrevistas pendientes: cuantas se copiaron y cuantas fallaron. */
public record SincronizacionResponse(int copiadas, int pendientes) {
}
