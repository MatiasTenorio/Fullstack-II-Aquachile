package com.duoc.aquachile_backend.ia;

import java.util.List;

/** Lo que se guarda (como JSON) y se muestra de un analisis de CV. */
public record ResultadoAnalisis(
        String resumen,
        List<String> fortalezas,
        List<String> brechas,
        List<CriterioEvaluado> criterios,
        List<PreguntaSugerida> preguntas,
        int puntaje,
        String nivel) {

    public record CriterioEvaluado(String id, String nombre, String descripcion, int peso, int puntaje, String evidencia) {
    }

    public record PreguntaSugerida(String pregunta, String objetivo) {
    }
}
