package com.duoc.aquachile_backend.ia;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Revision humana del analisis: si se esta de acuerdo o no con la orientacion de la IA, y por que. */
public record RevisionRequest(
        @NotNull(message = "Indica si estás de acuerdo con el análisis")
        AnalisisIa.Conclusion conclusion,
        @Size(max = 500, message = "El comentario no puede superar los 500 caracteres")
        String comentario) {
}
