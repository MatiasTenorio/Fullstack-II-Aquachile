package com.duoc.aquachile_backend.correo;

import com.duoc.aquachile_backend.auth.Permisos;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Correos", description = "Registro de los correos enviados con Resend y su resultado")
@RestController
@RequestMapping("/correos")
@RequiredArgsConstructor
public class CorreoController {

    private final CorreoEnviadoRepository repository;

    @Operation(summary = "Últimos 200 correos que el sistema intentó enviar, con su resultado (administrador)")
    @GetMapping
    @PreAuthorize(Permisos.SOLO_ADMIN)
    @Transactional(readOnly = true)
    public List<CorreoEnviadoResponse> listar() {
        return repository.findTop200ByOrderByEnviadoEnDescIdDesc().stream().map(CorreoEnviadoResponse::from).toList();
    }
}
