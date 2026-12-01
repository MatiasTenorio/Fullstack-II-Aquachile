package com.duoc.aquachile_backend.candidatos;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.duoc.aquachile_backend.auth.UsuarioActual;
import com.duoc.aquachile_backend.candidatos.dto.DashboardResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Pagina de inicio: cualquier usuario con sesion la consulta y recibe los indicadores de su rol. */
@Tag(name = "Dashboard", description = "Indicadores de la pantalla de inicio de cada rol")
@RestController
@RequestMapping("/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @Operation(summary = "Indicadores del inicio según el rol del usuario")

    @GetMapping
    public DashboardResponse indicadores(@AuthenticationPrincipal Jwt jwt) {
        return dashboardService.indicadores(UsuarioActual.from(jwt));
    }
}
