package com.duoc.aquachile_backend.drive;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.duoc.aquachile_backend.auth.Permisos;
import com.duoc.aquachile_backend.candidatos.CandidatoResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Google Drive", description = "Carpeta de cada candidato en Google Drive")
@RestController
@RequiredArgsConstructor
public class CarpetaDriveController {

    private final CarpetaCandidatoService carpetaCandidatoService;

    /** Reintenta crear la carpeta de un candidato cuando Drive fallo al crearlo. */
    @Operation(summary = "Crear la carpeta del candidato en Google Drive")
    @PostMapping("/candidatos/{id}/carpeta-drive")
    @PreAuthorize(Permisos.SOLO_ANALISTA)
    public CandidatoResponse crearCarpeta(@PathVariable Long id) {
        return carpetaCandidatoService.asegurarPorId(id);
    }
}
