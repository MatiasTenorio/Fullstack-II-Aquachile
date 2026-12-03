package com.duoc.aquachile_backend.googlecalendar;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.duoc.aquachile_backend.auth.Permisos;
import com.duoc.aquachile_backend.auth.UsuarioActual;
import java.net.URI;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Google Calendar", description = "Conectar la cuenta de Google del evaluador")
@RestController
@RequestMapping("/google/calendar")
@RequiredArgsConstructor
public class GoogleCalendarController {

    private final GoogleCalendarService calendarService;

    @Operation(summary = "Ver si la cuenta de Google del evaluador está conectada")

    @GetMapping("/estado")
    @PreAuthorize(Permisos.SOLO_EVALUADOR)
    public GoogleCalendarEstadoResponse estado(@AuthenticationPrincipal Jwt jwt) {
        return calendarService.estado(UsuarioActual.from(jwt));
    }

    /** Devuelve la direccion de Google a la que el navegador debe ir para autorizar. */
    @Operation(summary = "Obtener la dirección para autorizar Google Calendar")
    @PostMapping("/autorizacion")
    @PreAuthorize(Permisos.SOLO_EVALUADOR)
    public Map<String, String> autorizacion(@AuthenticationPrincipal Jwt jwt) {
        return Map.of("url", calendarService.urlAutorizacion(UsuarioActual.from(jwt)));
    }

    /**
     * Google redirige aqui al navegador despues de la autorizacion. No lleva el token de sesion
     * (es una redireccion), por eso es publico: el usuario se identifica con el parametro "state".
     * Siempre termina redirigiendo al calendario del frontend.
     */
    @SecurityRequirements // publico: Google redirige aqui sin token
    @Operation(summary = "Regreso desde Google después de autorizar (lo usa Google, no el frontend)")
    @GetMapping("/callback")
    public ResponseEntity<Void> callback(@RequestParam(required = false) String code,
                                         @RequestParam(required = false) String state,
                                         @RequestParam(required = false) String error) {
        String destino = calendarService.completarConexion(code, state, error);
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(destino)).build();
    }

    /** El calendario lo llama al abrirse: copia las entrevistas que aun no estan en Google Calendar. */
    @Operation(summary = "Copiar a Google Calendar las entrevistas agendadas que aún no están allá")
    @PostMapping("/sincronizacion")
    @PreAuthorize(Permisos.SOLO_EVALUADOR)
    public SincronizacionResponse sincronizar(@AuthenticationPrincipal Jwt jwt) {
        return calendarService.sincronizarPendientes(UsuarioActual.from(jwt).id());
    }

    @Operation(summary = "Desconectar la cuenta de Google")

    @DeleteMapping("/conexion")
    @PreAuthorize(Permisos.SOLO_EVALUADOR)
    public GoogleCalendarEstadoResponse desconectar(@AuthenticationPrincipal Jwt jwt) {
        return calendarService.desconectar(UsuarioActual.from(jwt));
    }
}
