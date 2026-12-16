package com.duoc.aquachile_backend.notificaciones;

/** La solicitud se finalizo (con informe) o se cancelo: se informa al candidato y, si finalizo, al analista. */
public record SolicitudCerradaEvento(DatosSolicitudCorreo datos, String candidatoCorreo, boolean finalizada) {
}
