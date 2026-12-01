package com.duoc.aquachile_backend.postulaciones;

import jakarta.validation.constraints.NotNull;

/** El analista elige al evaluador responsable de la solicitud que nace de la postulacion. */
public record CrearSolicitudRequest(@NotNull(message = "Selecciona el evaluador responsable") Long responsableId) {
}
