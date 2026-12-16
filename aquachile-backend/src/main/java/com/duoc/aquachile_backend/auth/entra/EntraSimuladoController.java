package com.duoc.aquachile_backend.auth.entra;

import com.duoc.aquachile_backend.auth.dto.LoginRequest;
import com.duoc.aquachile_backend.auth.dto.LoginResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Acceso corporativo (simulación Entra ID)",
        description = "Simulación académica del flujo OpenID Connect de Microsoft Entra ID; no se conecta a Microsoft")
@RestController
@RequestMapping("/auth/entra-simulado")
@RequiredArgsConstructor
public class EntraSimuladoController {

    private final EntraSimuladoService service;

    public record CanjeRequest(@NotBlank(message = "Falta el código") String codigo) {
    }

    @SecurityRequirements
    @Operation(summary = "Paso 1 (simulado): autenticar la cuenta corporativa y obtener un código de un solo uso")
    @PostMapping("/autorizar")
    public Map<String, Object> autorizar(@Valid @RequestBody LoginRequest request) {
        return service.autorizar(request);
    }

    @SecurityRequirements
    @Operation(summary = "Paso 2: canjear el código por la sesión del sistema (JWT)")
    @PostMapping("/token")
    public LoginResponse token(@Valid @RequestBody CanjeRequest request) {
        return service.canjear(request.codigo());
    }
}
