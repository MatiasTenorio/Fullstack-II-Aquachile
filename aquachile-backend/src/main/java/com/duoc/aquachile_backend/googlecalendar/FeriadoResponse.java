package com.duoc.aquachile_backend.googlecalendar;

import java.time.LocalDate;

/** Feriado de Chile leido del calendario publico de feriados de Google. */
public record FeriadoResponse(LocalDate fecha, String nombre) {
}
