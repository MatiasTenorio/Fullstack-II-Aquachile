package com.duoc.aquachile_backend.solicitud;

/**
 * Resultado general de la evaluacion psicolaboral, que el evaluador indica al finalizar. Es un resumen
 * para la gestion: el detalle esta en el informe. No lo ve el candidato.
 */
public enum ResultadoGeneral {
    RECOMENDABLE("Recomendable"),
    RECOMENDABLE_CON_OBSERVACIONES("Recomendable con observaciones"),
    NO_RECOMENDABLE("No recomendable");

    private final String etiqueta;

    ResultadoGeneral(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }
}
