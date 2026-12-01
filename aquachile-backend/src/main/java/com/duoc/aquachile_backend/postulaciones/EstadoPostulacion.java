package com.duoc.aquachile_backend.postulaciones;

/**
 * RECIBIDA: llego desde el portal y espera revision. EN_EVALUACION: el analista creo la solicitud de
 * evaluacion. DESCARTADA: el analista la descarto (con motivo); se puede reabrir.
 */
public enum EstadoPostulacion {
    RECIBIDA,
    EN_EVALUACION,
    DESCARTADA
}
