package com.duoc.aquachile_backend.ofertas;

import com.duoc.aquachile_backend.auth.Usuario;
import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Oferta laboral que se publica en el portal publico de empleos. */
@Entity
@Table(name = "ofertas")
@Getter
@Setter
@NoArgsConstructor
public class Oferta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 160)
    private String cargo;

    @Column(name = "familia_cargo", nullable = false, length = 60)
    private String familiaCargo;

    @Column(nullable = false, length = 160)
    private String ubicacion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Modalidad modalidad;

    @Column(nullable = false)
    private int cupos;

    @Column(nullable = false, length = 4000)
    private String descripcion;

    /** Un elemento por linea. */
    @Column(nullable = false, length = 4000)
    private String funciones;

    /** Un elemento por linea. */
    @Column(nullable = false, length = 4000)
    private String requisitos;

    /** Un elemento por linea. */
    @Column(nullable = false, length = 4000)
    private String beneficios;

    /** Sueldo bruto mensual en pesos chilenos. */
    @Column(name = "sueldo_min", nullable = false)
    private long sueldoMin;

    /** Vacio cuando el sueldo es un monto fijo (sueldoMin). */
    @Column(name = "sueldo_max")
    private Long sueldoMax;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoOferta estado = EstadoOferta.BORRADOR;

    /** Fecha de la primera publicacion. */
    @Column(name = "fecha_publicacion")
    private Instant fechaPublicacion;

    /** Ultimo dia para postular (opcional). Despues de esa fecha el portal deja de mostrarla. */
    @Column(name = "fecha_cierre")
    private java.time.LocalDate fechaCierre;

    @Enumerated(EnumType.STRING)
    @Column(name = "motivo_cierre", length = 30)
    private MotivoCierre motivoCierre;

    @Column(name = "comentario_cierre", length = 300)
    private String comentarioCierre;

    @Column(name = "cerrada_en")
    private Instant cerradaEn;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "creada_por_id")
    private Usuario creadaPor;

    @Column(name = "creada_en", nullable = false)
    private Instant creadaEn = Instant.now();

    @Column(name = "actualizada_en", nullable = false)
    private Instant actualizadaEn = Instant.now();
}
