package com.duoc.aquachile_backend.ia;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.duoc.aquachile_backend.auth.Permisos;
import com.duoc.aquachile_backend.auth.UsuarioActual;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Funciones de IA (Groq): estado y uso diario, analisis de CV de postulaciones y solicitudes (orientativo,
 * no se guarda) y el asistente de orientacion y tareas.
 */
@Tag(name = "Inteligencia artificial", description = "Análisis de CV con revisión humana y asistente (Groq)")
@RestController
@RequiredArgsConstructor
public class IaController {

    private final AnalisisCvService analisisService;
    private final AsistenteService asistenteService;

    /** Si la IA esta configurada en el servidor. */
    @Operation(summary = "Ver si la IA está configurada en el servidor y cuánto del límite diario se ha usado")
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

    @Operation(summary = "Analizar con IA el CV de una postulación (orientativo, no se guarda; la decisión es de una persona)")
    @PostMapping("/postulaciones/{id}/analisis-ia")
    @PreAuthorize(Permisos.SOLO_ANALISTA)
    public AnalisisIaResponse analizarPostulacion(@PathVariable Long id, @Valid @RequestBody TextoCvRequest datos,
                                                  @AuthenticationPrincipal Jwt jwt) {
        return analisisService.analizarPostulacion(id, datos.textoCv(), UsuarioActual.from(jwt));
    }

    // ---------- Solicitudes ----------

    @Operation(summary = "Ver el texto anonimizado del CV que se enviaría a la IA (solicitud)")
    @PostMapping("/solicitudes/{id}/analisis-ia/vista-previa")
    @PreAuthorize(Permisos.ANALISTA_O_EVALUADOR)
    public VistaPreviaResponse vistaPreviaSolicitud(@PathVariable Long id, @Valid @RequestBody TextoCvRequest datos,
                                                    @AuthenticationPrincipal Jwt jwt) {
        return analisisService.vistaPreviaSolicitud(id, datos.textoCv(), UsuarioActual.from(jwt));
    }

    @Operation(summary = "Analizar con IA el CV de una solicitud (orientativo, no se guarda; la decisión es de una persona)")
    @PostMapping("/solicitudes/{id}/analisis-ia")
    @PreAuthorize(Permisos.ANALISTA_O_EVALUADOR)
    public AnalisisIaResponse analizarSolicitud(@PathVariable Long id, @Valid @RequestBody TextoCvRequest datos,
                                                @AuthenticationPrincipal Jwt jwt) {
        return analisisService.analizarSolicitud(id, datos.textoCv(), UsuarioActual.from(jwt));
    }

    // ---------- Asistente ----------

    @Operation(summary = "Preguntar al asistente de orientación y tareas")
    @PostMapping("/asistente/mensajes")
    public AsistenteResponse preguntar(@Valid @RequestBody AsistenteRequest datos, @AuthenticationPrincipal Jwt jwt) {
        return asistenteService.responder(datos, UsuarioActual.from(jwt));
    }
}
