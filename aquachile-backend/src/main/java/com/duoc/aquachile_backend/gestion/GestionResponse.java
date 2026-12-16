package com.duoc.aquachile_backend.gestion;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Panel de gestion para la jefatura: indicadores calculados con los datos guardados, carga por evaluador
 * y casos atrasados. Solo lectura.
 */
public record GestionResponse(
        Totales totales,
        Map<String, Long> solicitudesPorEstado,
        Map<String, Long> postulacionesPorEstado,
        Map<String, Long> resultados,
        List<CargaEvaluador> porEvaluador,
        List<Atrasada> atrasadas,
        List<Mes> porMes,
        int plazoDias) {

    public record Totales(long postulaciones, long solicitudes, long pendientes, long enProceso, long enPausa,
                          long finalizadas, long canceladas, long entrevistasAgendadas, long atrasadas,
                          Double promedioDiasCierre) {
    }

    /** Carga de trabajo de un evaluador: abiertas = pendientes + en proceso + en pausa. */
    public record CargaEvaluador(Long evaluadorId, String nombre, long pendientes, long enProceso, long enPausa,
                                 long finalizadas, long atrasadas, long entrevistasAgendadas, long abiertas) {
    }

    public record Atrasada(Long solicitudId, String candidato, String cargo, String evaluador, String estado,
                           LocalDate fechaSolicitud, LocalDate plazo, long diasAtraso) {
    }

    /** Solicitudes creadas y finalizadas por mes (para el grafico de tendencia). */
    public record Mes(String mes, long creadas, long finalizadas) {
    }
}
