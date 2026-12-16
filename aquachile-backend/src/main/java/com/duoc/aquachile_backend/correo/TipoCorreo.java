package com.duoc.aquachile_backend.correo;

/** Evento que genero cada correo (se guarda en el registro de envios). */
public enum TipoCorreo {
    CODIGO_PASSWORD("Código de contraseña"),
    POSTULACION_RECIBIDA("Confirmación de postulación"),
    POSTULACION_NUEVA("Aviso de nueva postulación"),
    POSTULACION_DESCARTADA("Postulación no seleccionada"),
    SOLICITUD_CREADA("Solicitud creada"),
    SOLICITUD_ASIGNADA("Solicitud asignada"),
    ENTREVISTA_AGENDADA("Entrevista agendada"),
    ENTREVISTA_REPROGRAMADA("Entrevista reprogramada"),
    ENTREVISTA_CANCELADA("Entrevista cancelada"),
    PROCESO_FINALIZADO("Proceso finalizado"),
    PROCESO_CERRADO("Proceso cerrado");

    private final String etiqueta;

    TipoCorreo(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }
}
