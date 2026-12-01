package com.duoc.aquachile_backend.ia;

import com.duoc.aquachile_backend.auth.Usuario;
import com.duoc.aquachile_backend.postulaciones.Postulacion;
import com.duoc.aquachile_backend.solicitud.Solicitud;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

/** Un analisis de CV hecho con IA, para una postulacion o para una solicitud, y su revision humana. */
@Getter
@Setter
@Entity
@Table(name = "analisis_ia")
public class AnalisisIa {

    public enum Conclusion { DE_ACUERDO, CON_DIFERENCIAS }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "postulacion_id")
    private Postulacion postulacion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "solicitud_id")
    private Solicitud solicitud;

    /** ResultadoAnalisis en JSON. */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String resultado;

    @Column(nullable = false)
    private int puntaje;

    @Column(nullable = false, length = 100)
    private String modelo;

    @Column(name = "caracteres_enviados", nullable = false)
    private int caracteresEnviados;

    @Column(name = "datos_ocultados", nullable = false)
    private int datosOcultados;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "generado_por_id", nullable = false)
    private Usuario generadoPor;

    @Column(name = "generado_en", nullable = false)
    private Instant generadoEn = Instant.now();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "revisado_por_id")
    private Usuario revisadoPor;

    @Column(name = "revisado_en")
    private Instant revisadoEn;

    @Enumerated(EnumType.STRING)
    @Column(name = "conclusion_revision", length = 20)
    private Conclusion conclusionRevision;

    @Column(name = "comentario_revision", length = 500)
    private String comentarioRevision;
}
