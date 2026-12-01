package com.duoc.aquachile_backend.notificaciones;

/** Se publica cuando llega una postulacion desde el portal: confirma la recepcion al postulante. */
public record PostulacionRecibidaEvento(Long postulacionId, String nombre, String correo, String cargo) {
}
