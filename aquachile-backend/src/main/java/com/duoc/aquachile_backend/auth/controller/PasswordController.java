package com.duoc.aquachile_backend.auth.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import com.duoc.aquachile_backend.auth.dto.MensajeResponse;
import com.duoc.aquachile_backend.auth.dto.RestablecerPasswordRequest;
import com.duoc.aquachile_backend.auth.dto.SolicitarCodigoRequest;
import com.duoc.aquachile_backend.auth.service.PasswordService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints sin sesion: quien olvido su contrasena (o entra por primera vez) todavia no puede iniciar sesion. */
@Tag(name = "Contraseña", description = "Primer ingreso y recuperación de contraseña con código enviado por correo")
@RestController
@RequestMapping("/auth/password")
@RequiredArgsConstructor
public class PasswordController {

    private final PasswordService passwordService;

    @SecurityRequirements // publico: no necesita token
    @Operation(summary = "Enviar un código de 6 dígitos al correo para definir o recuperar la contraseña")
    @PostMapping("/codigo")
    public MensajeResponse solicitarCodigo(@Valid @RequestBody SolicitarCodigoRequest request) {
        return passwordService.solicitarCodigo(request.email());
    }

    @SecurityRequirements // publico: no necesita token
    @Operation(summary = "Definir una contraseña nueva con el código recibido")
    @PostMapping("/restablecer")
    public MensajeResponse restablecer(@Valid @RequestBody RestablecerPasswordRequest request) {
        return passwordService.restablecer(request);
    }
}
