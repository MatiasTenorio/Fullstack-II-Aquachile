package com.duoc.aquachile_backend.ia;

import java.time.Instant;

/** Analisis guardado, con quien lo genero y su revision humana (si ya la tiene). */
public record AnalisisIaResponse(
        Long id,
        ResultadoAnalisis resultado,
        String modelo,
        int caracteresEnviados,
        int datosOcultados,
        String generadoPor,
        Instant generadoEn,
        boolean revisado,
        String revisadoPor,
        Instant revisadoEn,
        AnalisisIa.Conclusion conclusion,
        String comentario) {
}
