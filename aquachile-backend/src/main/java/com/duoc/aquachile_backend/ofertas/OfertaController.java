package com.duoc.aquachile_backend.ofertas;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.duoc.aquachile_backend.auth.Permisos;
import com.duoc.aquachile_backend.auth.UsuarioActual;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Administracion de ofertas: la hacen el analista de reclutamiento y el administrador. */
@Tag(name = "Ofertas", description = "Administración de ofertas laborales (analista y administrador)")
@RestController
@RequestMapping("/ofertas")
@RequiredArgsConstructor
@PreAuthorize(Permisos.ANALISTA_O_ADMIN)
public class OfertaController {

    private final OfertaService ofertaService;

    /** Todas las ofertas (borradores, publicadas y despublicadas), con su cantidad de postulaciones. */
    @Operation(summary = "Listar ofertas con filtros y su número de postulaciones")
    @GetMapping
    public List<OfertaResponse> listar(OfertaFiltro filtro) {
        return ofertaService.listar(filtro);
    }

    @Operation(summary = "Ver una oferta")
    @GetMapping("/{id}")
    public OfertaResponse obtener(@PathVariable Long id) {
        return ofertaService.obtener(id);
    }

    /** Crea la oferta como borrador; no aparece en el portal hasta publicarla. */
    @Operation(summary = "Crear una oferta (queda como borrador)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OfertaResponse crear(@Valid @RequestBody OfertaRequest request, @AuthenticationPrincipal Jwt jwt) {
        return ofertaService.crear(request, UsuarioActual.from(jwt));
    }

    @Operation(summary = "Editar una oferta")
    @PutMapping("/{id}")
    public OfertaResponse actualizar(@PathVariable Long id, @Valid @RequestBody OfertaRequest request,
                                     @AuthenticationPrincipal Jwt jwt) {
        return ofertaService.actualizar(id, request, UsuarioActual.from(jwt));
    }

    /** {"publicada": true} la publica en el portal; {"publicada": false} la retira. */
    @Operation(summary = "Publicar u ocultar una oferta del portal")
    @PatchMapping("/{id}/publicacion")
    public OfertaResponse cambiarPublicacion(@PathVariable Long id, @Valid @RequestBody PublicacionRequest request,
                                             @AuthenticationPrincipal Jwt jwt) {
        return ofertaService.cambiarPublicacion(id, request.publicada(), UsuarioActual.from(jwt));
    }

    @Operation(summary = "Cerrar la oferta por falta de cupos o decisión administrativa")
    @PatchMapping("/{id}/cierre")
    public OfertaResponse cerrar(@PathVariable Long id, @Valid @RequestBody CierreRequest request,
                                 @AuthenticationPrincipal Jwt jwt) {
        return ofertaService.cerrar(id, request, UsuarioActual.from(jwt));
    }

    @Operation(summary = "Eliminar una oferta sin postulaciones")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        ofertaService.eliminar(id, UsuarioActual.from(jwt));
    }
}
