package com.duoc.aquachile_backend.ia;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.duoc.aquachile_backend.auth.Permisos;
import com.duoc.aquachile_backend.auth.UsuarioActual;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Funciones de IA (Groq): estado, analisis de CV de postulaciones y solicitudes con su revision
 * humana, y el asistente de orientacion y tareas.
 */
@Tag(name = "Inteligencia artificial", description = "Análisis de CV con revisión humana y asistente (Groq)")
@RestController
@RequiredArgsConstructor
public class IaController {

    private final AnalisisCvService analisisService;
    private final AsistenteService asistenteService;

    /** Si la IA esta configurada en el servidor. */
    @Operation(summary = "Ver si la IA está configurada en el servidor")
    @GetMapping("/ia/estado")
    public EstadoIaResponse estado() {
        return analisisService.estado();
    }

    // ---------- Postulaciones ----------

    @Operation(summary = "Ver el texto anonimizado del CV que se enviaría a la IA (postulación)")

    @PostMapping("/postulaciones/{id}/analisis-ia/vista-previa")
    @PreAuthorize(Permisos.SOLO_ANALISTA)
    public VistaPreviaResponse vistaPreviaPostulacion(@PathVariable Long id, @Valid @RequestBody TextoCvRequest datos) {
        return analisisService.vistaPreviaPostulacion(id, datos.textoCv());
    }

    @Operation(summary = "Analizar con IA el CV de una postulación (orientativo, requiere revisión humana)")

    @PostMapping("/postulaciones/{id}/analisis-ia")
    @PreAuthorize(Permisos.SOLO_ANALISTA)
    public AnalisisIaResponse analizarPostulacion(@PathVariable Long id, @Valid @RequestBody TextoCvRequest datos,
                                                  @AuthenticationPrincipal Jwt jwt) {
        return analisisService.analizarPostulacion(id, datos.textoCv(), UsuarioActual.from(jwt));
    }

    /** Ultimo analisis de la postulacion; 204 si no tiene. */
    @Operation(summary = "Último análisis con IA de una postulación (204 si no tiene)")
    @GetMapping("/postulaciones/{id}/analisis-ia")
    @PreAuthorize(Permisos.SOLO_ANALISTA)
    public ResponseEntity<AnalisisIaResponse> ultimoDePostulacion(@PathVariable Long id) {
        return analisisService.ultimoDePostulacion(id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    // ---------- Solicitudes ----------

    @Operation(summary = "Ver el texto anonimizado del CV que se enviaría a la IA (solicitud)")

    @PostMapping("/solicitudes/{id}/analisis-ia/vista-previa")
    @PreAuthorize(Permisos.ANALISTA_O_EVALUADOR)
    public VistaPreviaResponse vistaPreviaSolicitud(@PathVariable Long id, @Valid @RequestBody TextoCvRequest datos,
                                                    @AuthenticationPrincipal Jwt jwt) {
        return analisisService.vistaPreviaSolicitud(id, datos.textoCv(), UsuarioActual.from(jwt));
    }

    @Operation(summary = "Analizar con IA el CV de una solicitud (orientativo, requiere revisión humana)")

    @PostMapping("/solicitudes/{id}/analisis-ia")
    @PreAuthorize(Permisos.ANALISTA_O_EVALUADOR)
    public AnalisisIaResponse analizarSolicitud(@PathVariable Long id, @Valid @RequestBody TextoCvRequest datos,
                                                @AuthenticationPrincipal Jwt jwt) {
        return analisisService.analizarSolicitud(id, datos.textoCv(), UsuarioActual.from(jwt));
    }

    @Operation(summary = "Último análisis con IA de una solicitud (204 si no tiene)")

    @GetMapping("/solicitudes/{id}/analisis-ia")
    @PreAuthorize(Permisos.ANALISTA_O_EVALUADOR)
    public ResponseEntity<AnalisisIaResponse> ultimoDeSolicitud(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return analisisService.ultimoDeSolicitud(id, UsuarioActual.from(jwt))
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    // ---------- Revision humana ----------

    @Operation(summary = "Registrar la revisión humana de un análisis (de acuerdo o con diferencias)")

    @PostMapping("/analisis-ia/{id}/revision")
    @PreAuthorize(Permisos.ANALISTA_O_EVALUADOR)
    public AnalisisIaResponse revisar(@PathVariable Long id, @Valid @RequestBody RevisionRequest datos,
                                      @AuthenticationPrincipal Jwt jwt) {
        return analisisService.revisar(id, datos, UsuarioActual.from(jwt));
    }

    // ---------- Asistente ----------

    @Operation(summary = "Preguntar al asistente de orientación y tareas")

    @PostMapping("/asistente/mensajes")
    public AsistenteResponse preguntar(@Valid @RequestBody AsistenteRequest datos, @AuthenticationPrincipal Jwt jwt) {
        return asistenteService.responder(datos, UsuarioActual.from(jwt));
    }
}
