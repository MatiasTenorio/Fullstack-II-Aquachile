package com.duoc.aquachile_backend.notificaciones;

/** El analista descarto la postulacion: se avisa al postulante de forma respetuosa (sin el motivo interno). */
public record PostulacionDescartadaEvento(String nombre, String correo, String cargo) {
}
