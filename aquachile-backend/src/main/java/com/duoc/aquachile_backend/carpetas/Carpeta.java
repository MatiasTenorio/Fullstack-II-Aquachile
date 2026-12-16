package com.duoc.aquachile_backend.carpetas;

import com.duoc.aquachile_backend.candidatos.Candidato;
import com.duoc.aquachile_backend.ofertas.Oferta;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

/**
 * Carpeta privada de un proceso: se crea automaticamente con cada postulacion (o con una solicitud
 * creada a mano) y se identifica con el nombre del postulante y un codigo unico. Guarda el CV, el
 * informe psicolaboral y las anotaciones o transcripcion de la entrevista. Solo se accede desde la API,
 * con sesion y permisos: los archivos nunca son publicos.
 */
@Getter
@Setter
@Entity
@Table(name = "carpetas")
public class Carpeta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Codigo unico visible, por ejemplo AQ-7K3M9Q. */
    @Column(nullable = false, unique = true, length = 20)
    private String codigo;

    @Column(nullable = false, length = 200)
    private String nombre;

    /** Id de la carpeta en el almacenamiento (Google Drive o disco local). */
    @Column(name = "almacen_id", nullable = false, length = 200)
    private String almacenId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidato_id", nullable = false)
    private Candidato candidato;

    /** Oferta a la que postulo (vacia si la solicitud se creo sin postulacion). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "oferta_id")
    private Oferta oferta;

    @Column(name = "creada_en", nullable = false)
    private Instant creadaEn = Instant.now();
}
