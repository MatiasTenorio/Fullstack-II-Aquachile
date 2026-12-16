package com.duoc.aquachile_backend.correo;

import java.time.Instant;

public record CorreoEnviadoResponse(Long id, String tipo, String tipoEtiqueta, String destinatario, String entregadoA,
                                    String asunto, EstadoEnvio estado, String detalle, String proveedor, Instant enviadoEn) {

    public static CorreoEnviadoResponse from(CorreoEnviado c) {
        return new CorreoEnviadoResponse(c.getId(), c.getTipo().name(), c.getTipo().getEtiqueta(), c.getDestinatario(),
                c.getEntregadoA(), c.getAsunto(), c.getEstado(), c.getDetalle(), c.getProveedor(), c.getEnviadoEn());
    }
}
