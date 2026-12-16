package com.duoc.aquachile_backend.postulaciones;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.duoc.aquachile_backend.auth.Permisos;
import com.duoc.aquachile_backend.auth.UsuarioActual;
import com.duoc.aquachile_backend.solicitud.SolicitudResponse;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Revision de postulaciones: solo el analista de reclutamiento (contienen datos personales y CV). */
@Tag(name = "Postulaciones", description = "Revisión de postulaciones recibidas desde el portal (analista)")
@RestController
@RequestMapping("/postulaciones")
@RequiredArgsConstructor
@PreAuthorize(Permisos.SOLO_ANALISTA)
public class PostulacionController {

    private final PostulacionService postulacionService;

    @Operation(summary = "Listar postulaciones con filtros")
    @GetMapping
    public List<PostulacionResumenResponse> listar(PostulacionFiltro filtro) {
        return postulacionService.listar(filtro);
    }

    @Operation(summary = "Ver el detalle de una postulación")
    @GetMapping("/{id}")
    public PostulacionResponse obtener(@PathVariable Long id) {
        return postulacionService.obtener(id);
    }

    @Operation(summary = "Ver la carpeta privada de la postulación: código único y archivos guardados")
    @GetMapping("/{id}/carpeta")
    public com.duoc.aquachile_backend.carpetas.CarpetaResponse carpeta(@PathVariable Long id) {
        return postulacionService.carpeta(id);
    }

    @Operation(summary = "Descargar el CV de la postulación")
    @GetMapping("/{id}/cv")
    public ResponseEntity<byte[]> descargarCv(@PathVariable Long id) {
        return postulacionService.descargarCv(id).comoRespuesta();
    }

    /** Crea la solicitud de evaluacion con el candidato, el cargo de la oferta y una copia del CV. */
    @Operation(summary = "Crear la solicitud de evaluación desde la postulación")
    @PostMapping("/{id}/solicitud")
    @ResponseStatus(HttpStatus.CREATED)
    public SolicitudResponse crearSolicitud(@PathVariable Long id, @Valid @RequestBody CrearSolicitudRequest request,
                                            @AuthenticationPrincipal Jwt jwt) {
        return postulacionService.crearSolicitud(id, request.responsableId(), UsuarioActual.from(jwt));
    }

    @Operation(summary = "Descartar la postulación con un motivo")
    @PostMapping("/{id}/descarte")
    public PostulacionResponse descartar(@PathVariable Long id, @Valid @RequestBody DescartarRequest request,
                                         @AuthenticationPrincipal Jwt jwt) {
        return postulacionService.descartar(id, request.motivo(), UsuarioActual.from(jwt));
    }

    @Operation(summary = "Reabrir una postulación descartada")
    @PostMapping("/{id}/reapertura")
    public PostulacionResponse reabrir(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return postulacionService.reabrir(id, UsuarioActual.from(jwt));
    }
}
