package com.duoc.aquachile_backend.gestion;

import com.duoc.aquachile_backend.auth.Permisos;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Gestión", description = "Panel de jefatura: indicadores, carga por evaluador y casos atrasados (solo lectura)")
@RestController
@RequestMapping("/gestion")
@RequiredArgsConstructor
public class GestionController {

    private final GestionService gestionService;

    @Operation(summary = "Indicadores de gestión, con filtros opcionales por evaluador y fechas")
    @GetMapping
    @PreAuthorize(Permisos.GESTION)
    public GestionResponse indicadores(@RequestParam(required = false) Long evaluadorId,
                                       @RequestParam(required = false) LocalDate desde,
                                       @RequestParam(required = false) LocalDate hasta) {
        return gestionService.indicadores(evaluadorId, desde, hasta);
    }
}
