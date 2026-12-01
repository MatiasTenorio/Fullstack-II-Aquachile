package com.duoc.aquachile_backend.ia;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Texto del CV, extraido en el navegador desde el PDF o DOCX que ya esta guardado en el sistema. */
public record TextoCvRequest(
        @NotBlank(message = "No se pudo leer texto del CV")
        @Size(max = 60000, message = "El CV es demasiado largo para analizarlo")
        String textoCv) {
}
