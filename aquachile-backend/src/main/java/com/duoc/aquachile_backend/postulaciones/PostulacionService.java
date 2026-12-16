package com.duoc.aquachile_backend.postulaciones;

import com.duoc.aquachile_backend.auditoria.RegistroAcciones;
import com.duoc.aquachile_backend.auditoria.TipoAccion;
import com.duoc.aquachile_backend.auth.UsuarioActual;
import com.duoc.aquachile_backend.candidatos.Candidato;
import com.duoc.aquachile_backend.candidatos.CandidatoRepository;
import com.duoc.aquachile_backend.drive.AlmacenArchivos;
import com.duoc.aquachile_backend.drive.ArchivoDescargado;
import com.duoc.aquachile_backend.drive.ArchivoUtil;
import com.duoc.aquachile_backend.carpetas.Carpeta;
import com.duoc.aquachile_backend.carpetas.CarpetaResponse;
import com.duoc.aquachile_backend.carpetas.CarpetaService;
import com.duoc.aquachile_backend.notificaciones.PostulacionDescartadaEvento;
import com.duoc.aquachile_backend.notificaciones.PostulacionRecibidaEvento;
import com.duoc.aquachile_backend.ofertas.Oferta;
import com.duoc.aquachile_backend.ofertas.OfertaService;
import com.duoc.aquachile_backend.solicitud.Solicitud;
import com.duoc.aquachile_backend.solicitud.SolicitudArchivoService;
import com.duoc.aquachile_backend.solicitud.SolicitudCreateRequest;
import com.duoc.aquachile_backend.solicitud.SolicitudResponse;
import com.duoc.aquachile_backend.solicitud.SolicitudService;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * Postulaciones: llegan desde el portal publico con el CV, y el analista las revisa para crear
 * la solicitud de evaluacion o descartarlas. Ninguna decision es automatica.
 */
@Service
@RequiredArgsConstructor
public class PostulacionService {

    private static final Set<String> FORMATOS_CV = Set.of("pdf", "doc", "docx");

    private final PostulacionRepository postulacionRepository;
    private final CandidatoRepository candidatoRepository;
    private final OfertaService ofertaService;
    private final CarpetaService carpetaService;
    private final AlmacenArchivos almacen;
    private final SolicitudService solicitudService;
    private final SolicitudArchivoService solicitudArchivoService;
    private final RegistroAcciones registro;
    private final ApplicationEventPublisher eventos;

    // ---------- Portal publico ----------

    /**
     * Registra la postulacion: reutiliza al candidato si ya existe uno con ese correo (o lo crea),
     * crea automaticamente la carpeta privada de esta postulacion (nombre del postulante + codigo unico,
     * asociada a la oferta) y guarda alli el CV. Todo en una transaccion: si algo falla, no queda una
     * postulacion a medias.
     */
    @Transactional
    public PostulacionPublicaResponse postular(Long ofertaId, PostulacionPublicaRequest datos, MultipartFile cv) {
        Oferta oferta = ofertaService.buscarPublicada(ofertaId);
        String extension = ArchivoUtil.validar(cv, FORMATOS_CV);
        byte[] contenido = ArchivoUtil.leer(cv, extension);

        String correo = datos.correo().trim().toLowerCase(Locale.ROOT);
        Candidato candidato = candidatoRepository.findFirstByCorreoIgnoreCaseOrderByIdAsc(correo)
                .orElseGet(() -> nuevoCandidato(datos, correo));
        if (candidato.getTelefono() == null) {
            candidato.setTelefono(datos.telefono().trim());
        }
        if (postulacionRepository.existsByOfertaIdAndCandidatoId(oferta.getId(), candidato.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe una postulación a esta oferta con ese correo");
        }

        Carpeta carpeta = carpetaService.crear(candidato, oferta);
        String nombreArchivo = "CV - " + carpeta.getCodigo() + "." + extension;
        String archivoId = almacen.subir(carpeta.getAlmacenId(), nombreArchivo, ArchivoUtil.contentType(extension), contenido);

        Postulacion postulacion = new Postulacion();
        postulacion.setOferta(oferta);
        postulacion.setCandidato(candidato);
        postulacion.setCvDriveFileId(archivoId);
        postulacion.setCvNombreArchivo(nombreArchivo);
        postulacion.setCarpeta(carpeta);
        Postulacion guardada = postulacionRepository.save(postulacion);

        eventos.publishEvent(new PostulacionRecibidaEvento(guardada.getId(), datos.nombre().trim(), correo,
                oferta.getCargo()));
        return new PostulacionPublicaResponse(guardada.getId(),
                "Recibimos tu postulación (código " + carpeta.getCodigo() + "). El equipo de Reclutamiento y "
                        + "Selección revisará tus antecedentes y te enviamos una confirmación a tu correo.");
    }

    private Candidato nuevoCandidato(PostulacionPublicaRequest datos, String correo) {
        Candidato candidato = new Candidato();
        candidato.setNombre(datos.nombre().trim());
        candidato.setCorreo(correo);
        candidato.setTelefono(datos.telefono().trim());
        return candidatoRepository.save(candidato);
    }

    // ---------- Panel del analista ----------

    @Transactional(readOnly = true)
    public List<PostulacionResumenResponse> listar(PostulacionFiltro filtro) {
        Sort orden = Sort.by(Sort.Order.desc("creadaEn"), Sort.Order.desc("id"));
        return postulacionRepository.findAll(especificacion(filtro), orden).stream()
                .map(PostulacionResumenResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public PostulacionResponse obtener(Long id) {
        return aResponse(buscarEntidad(id));
    }

    @Transactional(readOnly = true)
    public ArchivoDescargado descargarCv(Long id) {
        Postulacion postulacion = buscarEntidad(id);
        return new ArchivoDescargado(postulacion.getCvNombreArchivo(), almacen.descargar(postulacion.getCvDriveFileId()));
    }

    /**
     * El analista crea la solicitud de evaluacion a partir de la postulacion: toma el candidato,
     * el cargo y la familia de la oferta, y copia el CV a la solicitud.
     */
    @Transactional
    public SolicitudResponse crearSolicitud(Long id, Long responsableId, UsuarioActual actual) {
        Postulacion postulacion = buscarEntidad(id);
        if (postulacion.getEstado() != EstadoPostulacion.RECIBIDA) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, postulacion.getEstado() == EstadoPostulacion.DESCARTADA
                    ? "La postulación está descartada; reábrela antes de crear la solicitud"
                    : "Esta postulación ya tiene una solicitud de evaluación");
        }
        Oferta oferta = postulacion.getOferta();
        SolicitudResponse creada = solicitudService.crear(new SolicitudCreateRequest(
                postulacion.getCandidato().getId(), responsableId, oferta.getCargo(), oferta.getFamiliaCargo()), actual);

        Solicitud solicitud = solicitudService.buscarEntidad(creada.id());
        SolicitudResponse conCv;
        if (postulacion.getCarpeta() != null) {
            // La solicitud trabaja sobre la misma carpeta privada de la postulacion (y su CV)
            solicitud.setCarpeta(postulacion.getCarpeta());
            solicitud.setCvDriveFileId(postulacion.getCvDriveFileId());
            solicitud.setCvNombreArchivo(postulacion.getCvNombreArchivo());
            conCv = solicitudService.aResponse(solicitud);
        } else {
            // Postulaciones anteriores a las carpetas: se copia el CV a una carpeta nueva de la solicitud
            byte[] cv = almacen.descargar(postulacion.getCvDriveFileId());
            conCv = solicitudArchivoService.guardarCv(creada.id(), cv, ArchivoUtil.extension(postulacion.getCvNombreArchivo()));
        }

        postulacion.setSolicitud(solicitud);
        postulacion.setEstado(EstadoPostulacion.EN_EVALUACION);
        return conCv;
    }

    @Transactional
    public PostulacionResponse descartar(Long id, String motivo, UsuarioActual actual) {
        Postulacion postulacion = buscarEntidad(id);
        if (postulacion.getEstado() != EstadoPostulacion.RECIBIDA) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Solo se puede descartar una postulación recibida");
        }
        postulacion.setEstado(EstadoPostulacion.DESCARTADA);
        postulacion.setMotivoDescarte(motivo.trim());
        registro.registrar(actual.id(), TipoAccion.POSTULACION_DESCARTADA,
                "Descartó la postulación " + referencia(postulacion), motivo.trim(), null);
        eventos.publishEvent(new PostulacionDescartadaEvento(postulacion.getCandidato().getNombre(),
                postulacion.getCandidato().getCorreo(), postulacion.getOferta().getCargo()));
        return aResponse(postulacion);
    }

    @Transactional
    public PostulacionResponse reabrir(Long id, UsuarioActual actual) {
        Postulacion postulacion = buscarEntidad(id);
        if (postulacion.getEstado() != EstadoPostulacion.DESCARTADA) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Solo se puede reabrir una postulación descartada");
        }
        postulacion.setEstado(EstadoPostulacion.RECIBIDA);
        postulacion.setMotivoDescarte(null);
        registro.registrar(actual, TipoAccion.POSTULACION_REABIERTA, "Reabrió la postulación " + referencia(postulacion));
        return aResponse(postulacion);
    }

    @Transactional(readOnly = true)
    public CarpetaResponse carpeta(Long id) {
        return carpetaService.describir(buscarEntidad(id));
    }

    @Transactional(readOnly = true)
    public Postulacion buscarEntidad(Long id) {
        return postulacionRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Postulación no encontrada"));
    }

    private PostulacionResponse aResponse(Postulacion postulacion) {
        long total = postulacionRepository.count((root, q, cb) ->
                cb.equal(root.get("candidato").get("id"), postulacion.getCandidato().getId()));
        return PostulacionResponse.from(postulacion, total);
    }

    /** "#5 de Ana Perez a Analista de Sistemas" para el historial de acciones. */
    private String referencia(Postulacion p) {
        return "#" + p.getId() + " de " + p.getCandidato().getNombre() + " a " + p.getOferta().getCargo();
    }

    private Specification<Postulacion> especificacion(PostulacionFiltro filtro) {
        return (root, query, cb) -> {
            List<Predicate> condiciones = new ArrayList<>();
            if (filtro.busqueda() != null && !filtro.busqueda().isBlank()) {
                Join<Postulacion, Candidato> candidato = root.join("candidato");
                String patron = "%" + filtro.busqueda().trim().toLowerCase() + "%";
                condiciones.add(cb.or(cb.like(cb.lower(candidato.get("nombre")), patron),
                        cb.like(cb.lower(candidato.get("correo")), patron)));
            }
            if (filtro.ofertaId() != null) {
                condiciones.add(cb.equal(root.get("oferta").get("id"), filtro.ofertaId()));
            }
            if (filtro.estado() != null) {
                condiciones.add(cb.equal(root.get("estado"), filtro.estado()));
            }
            return cb.and(condiciones.toArray(new Predicate[0]));
        };
    }
}
