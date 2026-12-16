package com.duoc.aquachile_backend.solicitud;

import com.duoc.aquachile_backend.auth.Permisos;
import com.duoc.aquachile_backend.auth.UsuarioActual;
import com.duoc.aquachile_backend.carpetas.CarpetaResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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

@Tag(name = "Carpeta privada", description = "Carpeta de cada proceso: CV, informe y anotaciones o transcripción de la entrevista")
@RestController
@RequestMapping("/solicitudes/{solicitudId}")
@RequiredArgsConstructor
public class AnotacionesController {

    private final AnotacionesService anotacionesService;

    @Operation(summary = "Ver la carpeta privada de la solicitud: código único y archivos guardados")
    @GetMapping("/carpeta")
    @PreAuthorize(Permisos.ANALISTA_O_EVALUADOR)
    public CarpetaResponse carpeta(@PathVariable Long solicitudId, @AuthenticationPrincipal Jwt jwt) {
        return anotacionesService.carpeta(solicitudId, UsuarioActual.from(jwt));
    }

    @Operation(summary = "Subir las anotaciones o la transcripción de la entrevista (PDF, DOC, DOCX o TXT, máx. 5 MB; "
            + "requiere confirmar la autorización del candidato)")
    @PostMapping(value = "/anotaciones", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(Permisos.SOLO_EVALUADOR)
    public SolicitudResponse subir(@PathVariable Long solicitudId, @RequestParam("archivo") MultipartFile archivo,
                                   @RequestParam(defaultValue = "false") boolean autorizado,
                                   @AuthenticationPrincipal Jwt jwt) {
        return anotacionesService.subir(solicitudId, archivo, autorizado, UsuarioActual.from(jwt));
    }

    @Operation(summary = "Descargar las anotaciones o la transcripción de la entrevista")
    @GetMapping("/anotaciones")
    @PreAuthorize(Permisos.ANALISTA_O_EVALUADOR)
    public ResponseEntity<byte[]> descargar(@PathVariable Long solicitudId, @AuthenticationPrincipal Jwt jwt) {
        return anotacionesService.descargar(solicitudId, UsuarioActual.from(jwt)).comoRespuesta();
    }
}
