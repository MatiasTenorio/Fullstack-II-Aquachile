package com.duoc.aquachile_backend.ia;

import java.util.List;

/**
 * Criterios con los que la IA revisa un CV. Son fijos y se muestran en pantalla junto a cada
 * puntaje, para que se sepa exactamente que se miro. El puntaje total lo calcula el sistema
 * (promedio ponderado), no el modelo.
 */
public final class CriteriosAnalisis {

    public record Criterio(String id, String nombre, String descripcion, int peso) {
    }

    public static final List<Criterio> TODOS = List.of(
            new Criterio("requisitos", "Requisitos del cargo",
                    "Cumple los requisitos pedidos (formación, certificaciones, licencias, años de experiencia).", 40),
            new Criterio("experiencia", "Experiencia en funciones similares",
                    "Ha realizado funciones parecidas a las del cargo y por cuánto tiempo.", 30),
            new Criterio("formacion", "Formación y especialización",
                    "Estudios, cursos y especializaciones relacionadas con el cargo.", 15),
            new Criterio("competencias", "Competencias transversales",
                    "Evidencia concreta de trabajo en equipo, comunicación, liderazgo u orientación a la seguridad.", 15));

    private CriteriosAnalisis() {
    }

    /** Coincidencia orientativa segun el puntaje: ALTA (75 o mas), MEDIA (50 a 74) o BAJA. */
    public static String nivel(int puntaje) {
        if (puntaje >= 75) {
            return "ALTA";
        }
        return puntaje >= 50 ? "MEDIA" : "BAJA";
    }
}
