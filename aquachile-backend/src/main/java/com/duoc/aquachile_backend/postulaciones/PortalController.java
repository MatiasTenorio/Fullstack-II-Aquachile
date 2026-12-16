package com.duoc.aquachile_backend.postulaciones;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import com.duoc.aquachile_backend.ofertas.Modalidad;
import com.duoc.aquachile_backend.ofertas.OfertaResponse;
import com.duoc.aquachile_backend.ofertas.OfertaService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Portal publico de empleos: no requiere iniciar sesion. Solo ve ofertas publicadas. */
@Tag(name = "Portal público", description = "Ofertas publicadas y postulación con CV, sin iniciar sesión")
@SecurityRequirements // publico: no necesita token
@RestController
@RequestMapping("/public/ofertas")
@RequiredArgsConstructor
public class PortalController {

    private final OfertaService ofertaService;
    private final PostulacionService postulacionService;

    @Operation(summary = "Ofertas publicadas (público)")
    @GetMapping
    public List<OfertaResponse> listar(@RequestParam(required = false) String busqueda,
                                       @RequestParam(required = false) String familiaCargo,
                                       @RequestParam(required = false) Modalidad modalidad,
                                       @RequestParam(required = false) String ubicacion) {
        return ofertaService.listarPublicadas(busqueda, familiaCargo, modalidad, ubicacion);
    }

    @Operation(summary = "Detalle de una oferta publicada (público)")
    @GetMapping("/{id}")
    public OfertaResponse obtener(@PathVariable Long id) {
        return ofertaService.obtenerPublicada(id);
    }

    /** Postulacion con los datos del postulante y su CV (PDF, DOC o DOCX, hasta 5 MB). */
    @Operation(summary = "Postular a una oferta con CV (público, multipart)")
    @PostMapping(value = "/{id}/postulaciones", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public PostulacionPublicaResponse postular(@PathVariable Long id,
                                               @Valid @ModelAttribute PostulacionPublicaRequest datos,
                                               @RequestParam(value = "cv", required = false) MultipartFile cv) {
        return postulacionService.postular(id, datos, cv);
    }
}
