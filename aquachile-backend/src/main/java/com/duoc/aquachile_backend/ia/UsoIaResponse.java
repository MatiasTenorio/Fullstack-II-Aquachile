package com.duoc.aquachile_backend.ia;

import java.time.Instant;

/**
 * Uso estimado de la IA en el dia, para avisar antes de llegar al limite gratuito de Groq.
 *
 * @param tokensUsados       tokens consumidos hoy por este servidor (estimacion: se reinicia si el servidor se reinicia)
 * @param limiteTokens       tokens diarios del plan gratuito (configurable)
 * @param consultasRestantes consultas diarias que quedan segun Groq (null si aun no hubo consultas)
 * @param limiteConsultas    consultas diarias del plan segun Groq (null si aun no hubo consultas)
 * @param porcentaje         porcentaje usado del limite que este mas cerca de agotarse (0 a 100)
 * @param nivel              NORMAL, ALTO (80 % o mas) o AGOTADO
 * @param disponibleDesde    si esta AGOTADO, cuando Groq vuelve a aceptar consultas
 */
public record UsoIaResponse(
        long tokensUsados,
        long limiteTokens,
        Integer consultasRestantes,
        Integer limiteConsultas,
        int porcentaje,
        String nivel,
        Instant disponibleDesde) {
}
