package com.duoc.aquachile_backend.postulaciones;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Campos de texto del formulario publico de postulacion (el CV llega como archivo aparte). */
public record PostulacionPublicaRequest(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 160, message = "El nombre no puede superar los 160 caracteres")
        String nombre,

        @NotBlank(message = "El correo es obligatorio")
        @Email(message = "El correo no tiene un formato válido")
        @Size(max = 160, message = "El correo no puede superar los 160 caracteres")
        String correo,

        @NotBlank(message = "El teléfono es obligatorio")
        @Pattern(regexp = "^\\+?[0-9 ()-]{8,20}$", message = "El teléfono no tiene un formato válido")
        String telefono,

        @NotNull(message = "Debes aceptar el uso de tus datos para postular")
        @AssertTrue(message = "Debes aceptar el uso de tus datos para postular")
        Boolean aceptaTerminos) {
}
