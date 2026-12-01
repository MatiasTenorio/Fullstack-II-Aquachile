package com.duoc.aquachile_backend.solicitud;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.duoc.aquachile_backend.auth.Permisos;
import com.duoc.aquachile_backend.auth.UsuarioActual;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "CV de solicitudes", description = "Subir y descargar el CV de una solicitud")
@RestController
@RequestMapping("/solicitudes/{solicitudId}/cv")
@RequiredArgsConstructor
public class SolicitudArchivoController {

    private final SolicitudArchivoService archivoService;

    @Operation(summary = "Subir o reemplazar el CV de la solicitud (PDF, DOC o DOCX, máx. 5 MB)")

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(Permisos.SOLO_ANALISTA)
    public SolicitudResponse subir(@PathVariable Long solicitudId,
                                   @RequestParam("archivo") MultipartFile archivo,
                                   @AuthenticationPrincipal Jwt jwt) {
        return archivoService.reemplazarCv(solicitudId, archivo, UsuarioActual.from(jwt));
    }

    @Operation(summary = "Descargar el CV de la solicitud")

    @GetMapping
    @PreAuthorize(Permisos.ANALISTA_O_EVALUADOR)
    public ResponseEntity<byte[]> descargar(@PathVariable Long solicitudId, @AuthenticationPrincipal Jwt jwt) {
        return archivoService.descargarCv(solicitudId, UsuarioActual.from(jwt)).comoRespuesta();
    }
}
