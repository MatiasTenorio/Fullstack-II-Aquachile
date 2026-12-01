package com.duoc.aquachile_backend.auth.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import com.duoc.aquachile_backend.auth.dto.LoginRequest;
import com.duoc.aquachile_backend.auth.dto.LoginResponse;
import com.duoc.aquachile_backend.auth.dto.UsuarioResponse;
import com.duoc.aquachile_backend.auth.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Autenticación", description = "Inicio de sesión y datos del usuario actual")
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @SecurityRequirements // publico: no necesita token
    @Operation(summary = "Iniciar sesión: devuelve el token JWT y los datos del usuario")
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    /** Devuelve el usuario dueno del token; el frontend lo usa para restaurar la sesion. */
    @Operation(summary = "Datos del usuario de la sesión actual")
    @GetMapping("/me")
    public UsuarioResponse me(@AuthenticationPrincipal Jwt jwt) {
        return authService.usuarioActual(jwt.getSubject());
    }
}
