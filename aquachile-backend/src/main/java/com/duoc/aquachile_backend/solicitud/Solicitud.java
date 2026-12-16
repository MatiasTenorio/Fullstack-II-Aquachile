package com.duoc.aquachile_backend.solicitud;

import com.duoc.aquachile_backend.auth.Usuario;
import com.duoc.aquachile_backend.candidatos.Candidato;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "solicitudes")
@Getter
@Setter
@NoArgsConstructor
public class Solicitud {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidato_id", nullable = false)
    private Candidato candidato;

    /** Debe pertenecer a la familia de cargo (ver CatalogoCargos). */
    @Column(nullable = false, length = 160)
    private String cargo;

    @Column(name = "familia_cargo", nullable = false, length = 60)
    private String familiaCargo;

    @Column(name = "fecha_solicitud", nullable = false)
    private LocalDate fechaSolicitud = LocalDate.now();

    /** Momento exacto del envio; las solicitudes anteriores a la migracion V7 lo tienen vacio. */
    @Column(name = "creada_en")
    private Instant creadaEn = Instant.now();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoSolicitud estado = EstadoSolicitud.PENDIENTE;

    /** Estado que tenia antes de pausarse (solo tiene valor mientras esta EN_PAUSA). */
    @Enumerated(EnumType.STRING)
    @Column(name = "estado_previo", length = 20)
    private EstadoSolicitud estadoPrevio;

    /** Profesional evaluador a cargo de la solicitud; lo elige el analista al crearla. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "responsable_id")
    private Usuario responsable;

    /** Analista que creo la solicitud; vacio en las anteriores a la migracion V9. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "analista_id")
    private Usuario analista;

    /** Id en Google Drive del CV del candidato para esta solicitud. */
    @Column(name = "cv_drive_file_id")
    private String cvDriveFileId;

    @Column(name = "cv_nombre_archivo", length = 160)
    private String cvNombreArchivo;

    /** Id del informe del psicologo (PDF, DOC o DOCX); es obligatorio para completar la solicitud. */
    @Column(name = "informe_drive_file_id")
    private String informeDriveFileId;

    /** Nombre del archivo tal como lo subio quien cargo el informe. */
    @Column(name = "informe_nombre_archivo", length = 160)
    private String informeNombreArchivo;

    /** Carpeta privada del proceso (la de la postulacion, o una propia si se creo sin postulacion). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "carpeta_id")
    private com.duoc.aquachile_backend.carpetas.Carpeta carpeta;

    /** Anotaciones o transcripcion de la entrevista (requiere la autorizacion del candidato). */
    @Column(name = "anotaciones_drive_file_id")
    private String anotacionesDriveFileId;

    @Column(name = "anotaciones_nombre_archivo", length = 160)
    private String anotacionesNombreArchivo;

    /** Cuando y quien confirmo que el candidato autorizo registrar o transcribir la entrevista. */
    @Column(name = "anotaciones_autorizadas_en")
    private Instant anotacionesAutorizadasEn;

    @Column(name = "anotaciones_autorizadas_por", length = 120)
    private String anotacionesAutorizadasPor;

    /** Resultado general que indica el evaluador al finalizar (resumen para la gestion). */
    @Enumerated(EnumType.STRING)
    @Column(name = "resultado_general", length = 40)
    private ResultadoGeneral resultadoGeneral;

    /** Momento en que la solicitud se finalizo o cancelo (para medir plazos). */
    @Column(name = "cerrada_en")
    private Instant cerradaEn;
}
