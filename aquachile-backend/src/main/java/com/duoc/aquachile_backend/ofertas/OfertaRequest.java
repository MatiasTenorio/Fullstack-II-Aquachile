package com.duoc.aquachile_backend.ofertas;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Datos para crear o editar una oferta. Funciones, requisitos y beneficios: un elemento por linea. */
public record OfertaRequest(
        @NotBlank(message = "El cargo es obligatorio")
        @Size(max = 160, message = "El cargo no puede superar los 160 caracteres")
        String cargo,

        @NotBlank(message = "La familia de cargo es obligatoria")
        @Size(max = 60, message = "La familia de cargo no puede superar los 60 caracteres")
        String familiaCargo,

        @NotBlank(message = "La ubicación es obligatoria")
        @Size(max = 160, message = "La ubicación no puede superar los 160 caracteres")
        String ubicacion,

        @NotNull(message = "La modalidad es obligatoria")
        Modalidad modalidad,

        @NotNull(message = "Indica la cantidad de cupos")
        @Min(value = 1, message = "Debe haber al menos 1 cupo")
        @Max(value = 500, message = "No puede haber más de 500 cupos")
        Integer cupos,

        @NotBlank(message = "La descripción es obligatoria")
        @Size(max = 4000, message = "La descripción no puede superar los 4000 caracteres")
        String descripcion,

        @NotBlank(message = "Indica al menos una función")
        @Size(max = 4000, message = "Las funciones no pueden superar los 4000 caracteres")
        String funciones,

        @NotBlank(message = "Indica al menos un requisito")
        @Size(max = 4000, message = "Los requisitos no pueden superar los 4000 caracteres")
        String requisitos,

        @NotBlank(message = "Indica al menos un beneficio")
        @Size(max = 4000, message = "Los beneficios no pueden superar los 4000 caracteres")
        String beneficios,

        @NotNull(message = "Indica el sueldo")
        @Positive(message = "El sueldo debe ser mayor que 0")
        Long sueldoMin,

        @Positive(message = "El sueldo máximo debe ser mayor que 0")
        Long sueldoMax,
        /** Ultimo dia para postular (opcional). */
        @jakarta.validation.constraints.FutureOrPresent(message = "La fecha de cierre no puede estar en el pasado")
        java.time.LocalDate fechaCierre) {

    /** Compatibilidad: oferta sin fecha de cierre. */
    public OfertaRequest(String cargo, String familiaCargo, String ubicacion, Modalidad modalidad, Integer cupos,
                         String descripcion, String funciones, String requisitos, String beneficios, Long sueldoMin,
                         Long sueldoMax) {
        this(cargo, familiaCargo, ubicacion, modalidad, cupos, descripcion, funciones, requisitos, beneficios,
                sueldoMin, sueldoMax, null);
    }
}
