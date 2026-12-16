package com.duoc.aquachile_backend.ofertas;

/** Por que se cerro una oferta. */
public enum MotivoCierre {
    SIN_CUPOS("Se completaron los cupos"),
    DECISION_ADMINISTRATIVA("Decisión administrativa");

    private final String etiqueta;

    MotivoCierre(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }
}
