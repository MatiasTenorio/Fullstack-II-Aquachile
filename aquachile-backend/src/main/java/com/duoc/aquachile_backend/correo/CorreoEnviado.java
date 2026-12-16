package com.duoc.aquachile_backend.correo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

/**
 * Registro de cada correo que el sistema intento enviar: a quien iba, a quien llego realmente (en modo
 * demostracion se redirige), el resultado y el error si lo hubo. No guarda el contenido del correo.
 */
@Getter
@Setter
@Entity
@Table(name = "correos_enviados")
public class CorreoEnviado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private TipoCorreo tipo;

    @Column(nullable = false, length = 200)
    private String destinatario;

    /** A quien se entrego de verdad (distinto de destinatario en modo demostracion). */
    @Column(name = "entregado_a", length = 200)
    private String entregadoA;

    @Column(nullable = false, length = 300)
    private String asunto;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoEnvio estado;

    @Column(length = 500)
    private String detalle;

    @Column(nullable = false, length = 30)
    private String proveedor;

    @Column(name = "enviado_en", nullable = false)
    private Instant enviadoEn = Instant.now();
}
