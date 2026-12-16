package com.duoc.aquachile_backend.postulaciones;

import com.duoc.aquachile_backend.candidatos.Candidato;
import com.duoc.aquachile_backend.ofertas.Oferta;
import com.duoc.aquachile_backend.solicitud.Solicitud;
import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Postulacion de un candidato a una oferta, enviada desde el portal publico con su CV. */
@Entity
@Table(name = "postulaciones")
@Getter
@Setter
@NoArgsConstructor
public class Postulacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "oferta_id", nullable = false)
    private Oferta oferta;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidato_id", nullable = false)
    private Candidato candidato;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoPostulacion estado = EstadoPostulacion.RECIBIDA;

    /** CV guardado en la carpeta privada de la postulacion. */
    @Column(name = "cv_drive_file_id", nullable = false)
    private String cvDriveFileId;

    @Column(name = "cv_nombre_archivo", nullable = false, length = 160)
    private String cvNombreArchivo;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "solicitud_id", unique = true)
    private Solicitud solicitud;

    @Column(name = "motivo_descarte", length = 500)
    private String motivoDescarte;

    @Column(name = "creada_en", nullable = false)
    private Instant creadaEn = Instant.now();

    /** Carpeta privada creada automaticamente al postular (nombre + codigo unico). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "carpeta_id")
    private com.duoc.aquachile_backend.carpetas.Carpeta carpeta;
}
