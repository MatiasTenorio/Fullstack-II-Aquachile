package com.duoc.aquachile_backend.ia;

import java.time.Instant;

/** Resultado de un analisis de CV. No se guarda: se muestra en pantalla como apoyo para la persona que decide. */
public record AnalisisIaResponse(
        ResultadoAnalisis resultado,
        String modelo,
        int caracteresEnviados,
        int datosOcultados,
        Instant generadoEn) {
}
