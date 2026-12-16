package com.duoc.aquachile_backend.ofertas;

import com.duoc.aquachile_backend.auditoria.RegistroAcciones;
import com.duoc.aquachile_backend.auditoria.TipoAccion;
import com.duoc.aquachile_backend.auth.UsuarioActual;
import com.duoc.aquachile_backend.auth.UsuarioRepository;
import com.duoc.aquachile_backend.postulaciones.PostulacionRepository;
import com.duoc.aquachile_backend.solicitud.CatalogoCargos;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Ofertas laborales: las administra el panel interno y el portal publico muestra las publicadas. */
@Service
@RequiredArgsConstructor
public class OfertaService {

    private static final java.time.ZoneId ZONA = java.time.ZoneId.of("America/Santiago");

    private final OfertaRepository ofertaRepository;
    private final PostulacionRepository postulacionRepository;
    private final UsuarioRepository usuarioRepository;
    private final RegistroAcciones registro;

    // ---------- Panel interno ----------

    @Transactional(readOnly = true)
    public List<OfertaResponse> listar(OfertaFiltro filtro) {
        Map<Long, Long> postulaciones = postulacionRepository.contarPorOfertaMapa();
        return ofertaRepository.findAll(especificacion(filtro), Sort.by(Sort.Order.desc("actualizadaEn"))).stream()
                .map(o -> OfertaResponse.from(o, postulaciones.getOrDefault(o.getId(), 0L)))
                .toList();
    }

    @Transactional(readOnly = true)
    public OfertaResponse obtener(Long id) {
        Oferta oferta = buscarEntidad(id);
        return OfertaResponse.from(oferta, postulacionRepository.countByOfertaId(id));
    }

    @Transactional
    public OfertaResponse crear(OfertaRequest request, UsuarioActual actual) {
        Oferta oferta = new Oferta();
        aplicar(oferta, request);
        oferta.setCreadaPor(usuarioRepository.getReferenceById(actual.id()));
        Oferta guardada = ofertaRepository.save(oferta);
        registro.registrar(actual, TipoAccion.OFERTA_CREADA,
                "Creó la oferta " + referencia(guardada) + " como borrador");
        return OfertaResponse.from(guardada, 0L);
    }

    @Transactional
    public OfertaResponse actualizar(Long id, OfertaRequest request, UsuarioActual actual) {
        Oferta oferta = buscarEntidad(id);
        aplicar(oferta, request);
        oferta.setActualizadaEn(Instant.now());
        registro.registrar(actual, TipoAccion.OFERTA_EDITADA, "Editó la oferta " + referencia(oferta));
        return OfertaResponse.from(oferta, postulacionRepository.countByOfertaId(id));
    }

    /** Publica la oferta en el portal o la retira. La fecha de publicacion es la de la primera vez. */
    @Transactional
    public OfertaResponse cambiarPublicacion(Long id, boolean publicar, UsuarioActual actual) {
        Oferta oferta = buscarEntidad(id);
        if (oferta.getEstado() == EstadoOferta.CERRADA) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La oferta está cerrada; crea una nueva para reabrir el proceso");
        }
        if (publicar) {
            if (oferta.getEstado() == EstadoOferta.PUBLICADA) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "La oferta ya está publicada");
            }
            oferta.setEstado(EstadoOferta.PUBLICADA);
            if (oferta.getFechaPublicacion() == null) {
                oferta.setFechaPublicacion(Instant.now());
            }
            registro.registrar(actual, TipoAccion.OFERTA_PUBLICADA, "Publicó la oferta " + referencia(oferta));
        } else {
            if (oferta.getEstado() != EstadoOferta.PUBLICADA) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "La oferta no está publicada");
            }
            oferta.setEstado(EstadoOferta.DESPUBLICADA);
            registro.registrar(actual, TipoAccion.OFERTA_DESPUBLICADA,
                    "Retiró del portal la oferta " + referencia(oferta));
        }
        oferta.setActualizadaEn(Instant.now());
        return OfertaResponse.from(oferta, postulacionRepository.countByOfertaId(id));
    }

    /**
     * Cierra la oferta por falta de cupos o por decision administrativa: sale del portal y ya no recibe
     * postulaciones. Las postulaciones recibidas siguen su curso.
     */
    @Transactional
    public OfertaResponse cerrar(Long id, CierreRequest request, UsuarioActual actual) {
        Oferta oferta = buscarEntidad(id);
        if (oferta.getEstado() == EstadoOferta.CERRADA) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La oferta ya está cerrada");
        }
        if (oferta.getEstado() == EstadoOferta.BORRADOR) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Una oferta en borrador no se cierra: elimínala si no se usará");
        }
        String comentario = request.comentario() == null || request.comentario().isBlank() ? null : request.comentario().trim();
        oferta.setEstado(EstadoOferta.CERRADA);
        oferta.setMotivoCierre(request.motivo());
        oferta.setComentarioCierre(comentario);
        oferta.setCerradaEn(Instant.now());
        oferta.setActualizadaEn(Instant.now());
        registro.registrar(actual.id(), TipoAccion.OFERTA_CERRADA, "Cerró la oferta " + referencia(oferta) + " ("
                + request.motivo().getEtiqueta() + ")", comentario, null);
        return OfertaResponse.from(oferta, postulacionRepository.countByOfertaId(id));
    }

    /** Solo se elimina una oferta sin postulaciones; las demas se despublican para no perder el historial. */
    @Transactional
    public void eliminar(Long id, UsuarioActual actual) {
        Oferta oferta = buscarEntidad(id);
        if (postulacionRepository.countByOfertaId(id) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La oferta tiene postulaciones y no se puede eliminar; despublícala para retirarla del portal");
        }
        registro.registrar(actual, TipoAccion.OFERTA_ELIMINADA, "Eliminó la oferta " + referencia(oferta));
        ofertaRepository.delete(oferta);
    }

    // ---------- Portal publico ----------

    @Transactional(readOnly = true)
    public List<OfertaResponse> listarPublicadas(String busqueda, String familiaCargo, Modalidad modalidad, String ubicacion) {
        OfertaFiltro filtro = new OfertaFiltro(busqueda, familiaCargo, modalidad, EstadoOferta.PUBLICADA, ubicacion);
        return ofertaRepository.findAll(especificacion(filtro), Sort.by(Sort.Order.desc("fechaPublicacion"))).stream()
                .map(o -> OfertaResponse.from(o, null))
                .toList();
    }

    @Transactional(readOnly = true)
    public OfertaResponse obtenerPublicada(Long id) {
        return OfertaResponse.from(buscarPublicada(id), null);
    }

    /** Una oferta en borrador o despublicada no existe para el publico. */
    @Transactional(readOnly = true)
    public Oferta buscarPublicada(Long id) {
        return ofertaRepository.findByIdAndEstado(id, EstadoOferta.PUBLICADA)
                .filter(o -> o.getFechaCierre() == null || !o.getFechaCierre().isBefore(java.time.LocalDate.now(ZONA)))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "La oferta no existe o ya no está disponible"));
    }

    @Transactional(readOnly = true)
    public Oferta buscarEntidad(Long id) {
        return ofertaRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Oferta no encontrada"));
    }

    /** "#3 Analista de Sistemas" para las descripciones del historial de acciones. */
    public static String referencia(Oferta oferta) {
        return "#" + oferta.getId() + " " + oferta.getCargo();
    }

    private void aplicar(Oferta oferta, OfertaRequest r) {
        String familia = r.familiaCargo().trim();
        String cargo = r.cargo().trim();
        CatalogoCargos.validar(familia, cargo);
        if (r.sueldoMax() != null && r.sueldoMax() < r.sueldoMin()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "El sueldo máximo no puede ser menor que el mínimo");
        }
        oferta.setCargo(cargo);
        oferta.setFamiliaCargo(familia);
        oferta.setUbicacion(r.ubicacion().trim());
        oferta.setModalidad(r.modalidad());
        oferta.setCupos(r.cupos());
        oferta.setDescripcion(r.descripcion().trim());
        oferta.setFunciones(limpiarLista(r.funciones()));
        oferta.setRequisitos(limpiarLista(r.requisitos()));
        oferta.setBeneficios(limpiarLista(r.beneficios()));
        oferta.setSueldoMin(r.sueldoMin());
        oferta.setSueldoMax(r.sueldoMax());
        oferta.setFechaCierre(r.fechaCierre());
    }

    /** Quita las lineas vacias y los espacios sobrantes de una lista escrita un elemento por linea. */
    static String limpiarLista(String texto) {
        return texto.lines().map(String::trim).filter(l -> !l.isEmpty())
                .map(l -> l.replaceFirst("^[-•*]\\s*", ""))
                .reduce((a, b) -> a + "\n" + b)
                .orElse("");
    }

    private Specification<Oferta> especificacion(OfertaFiltro filtro) {
        return (root, query, cb) -> {
            List<Predicate> condiciones = new ArrayList<>();
            if (filtro.busqueda() != null && !filtro.busqueda().isBlank()) {
                String patron = "%" + filtro.busqueda().trim().toLowerCase() + "%";
                condiciones.add(cb.or(
                        cb.like(cb.lower(root.get("cargo")), patron),
                        cb.like(cb.lower(root.get("ubicacion")), patron),
                        cb.like(cb.lower(root.get("descripcion")), patron)));
            }
            if (filtro.familiaCargo() != null && !filtro.familiaCargo().isBlank()) {
                condiciones.add(cb.equal(root.get("familiaCargo"), filtro.familiaCargo().trim()));
            }
            if (filtro.modalidad() != null) {
                condiciones.add(cb.equal(root.get("modalidad"), filtro.modalidad()));
            }
            if (filtro.estado() != null) {
                condiciones.add(cb.equal(root.get("estado"), filtro.estado()));
            }
            if (filtro.ubicacion() != null && !filtro.ubicacion().isBlank()) {
                condiciones.add(cb.like(cb.lower(root.get("ubicacion")), "%" + filtro.ubicacion().trim().toLowerCase() + "%"));
            }
            if (filtro.estado() == EstadoOferta.PUBLICADA) {
                // En el portal, una oferta con la fecha de cierre vencida ya no recibe postulaciones
                condiciones.add(cb.or(cb.isNull(root.get("fechaCierre")),
                        cb.greaterThanOrEqualTo(root.get("fechaCierre"), java.time.LocalDate.now(ZONA))));
            }
            return cb.and(condiciones.toArray(new Predicate[0]));
        };
    }
}
