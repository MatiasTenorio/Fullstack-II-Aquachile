package com.duoc.aquachile_backend.ia;

import com.duoc.aquachile_backend.auth.Rol;
import com.duoc.aquachile_backend.auth.UsuarioActual;
import com.duoc.aquachile_backend.auth.UsuarioRepository;
import com.duoc.aquachile_backend.entrevista.EstadoEntrevista;
import com.duoc.aquachile_backend.entrevista.EntrevistaRepository;
import com.duoc.aquachile_backend.entrevista.Entrevista;
import com.duoc.aquachile_backend.ofertas.EstadoOferta;
import com.duoc.aquachile_backend.ofertas.OfertaRepository;
import com.duoc.aquachile_backend.postulaciones.EstadoPostulacion;
import com.duoc.aquachile_backend.postulaciones.Postulacion;
import com.duoc.aquachile_backend.postulaciones.PostulacionRepository;
import com.duoc.aquachile_backend.solicitud.EstadoSolicitud;
import com.duoc.aquachile_backend.solicitud.Solicitud;
import com.duoc.aquachile_backend.solicitud.SolicitudRepository;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Asistente de orientacion y tareas. Responde dudas de como usar el sistema (con la guia) y
 * preguntas sobre el trabajo pendiente del usuario (con un resumen de sus datos actuales).
 * Para proteger a los candidatos, el resumen solo lleva numeros de solicitud, cargos y estados:
 * nunca nombres, correos ni CVs.
 */
@Service
@RequiredArgsConstructor
public class AsistenteService {

    private static final ZoneId CHILE = ZoneId.of("America/Santiago");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("EEEE dd-MM-yyyy HH:mm", Locale.forLanguageTag("es-CL"));
    private static final Set<EstadoSolicitud> ABIERTAS = Set.of(EstadoSolicitud.PENDIENTE, EstadoSolicitud.EN_PROCESO, EstadoSolicitud.EN_PAUSA);
    private static final int MAX_FILAS = 15;

    private final ClienteIa clienteIa;
    private final SolicitudRepository solicitudRepository;
    private final EntrevistaRepository entrevistaRepository;
    private final PostulacionRepository postulacionRepository;
    private final OfertaRepository ofertaRepository;
    private final UsuarioRepository usuarioRepository;

    private String guia;

    @Transactional(readOnly = true)
    public AsistenteResponse responder(AsistenteRequest pedido, UsuarioActual actual) {
        List<MensajeChat> mensajes = pedido.mensajes();
        if (!"usuario".equals(mensajes.get(mensajes.size() - 1).rol())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El último mensaje debe ser una pregunta");
        }
        List<MensajeIa> conversacion = new ArrayList<>();
        conversacion.add(MensajeIa.sistema(instrucciones(actual)));
        for (MensajeChat m : mensajes) {
            conversacion.add("usuario".equals(m.rol()) ? MensajeIa.usuario(m.texto()) : MensajeIa.asistente(m.texto()));
        }
        return new AsistenteResponse(clienteIa.completar(conversacion, false).strip());
    }

    String instrucciones(UsuarioActual actual) {
        return """
                Eres el asistente del sistema de evaluaciones psicolaborales de AquaChile. Ayudas a %s (rol: %s).
                Haces dos cosas:
                1) Orientas sobre como usar el sistema, solo con la GUIA de abajo. Indica la pantalla y su ruta (por ejemplo /postulaciones).
                2) Respondes sobre el trabajo pendiente del usuario, solo con los DATOS ACTUALES de abajo. Menciona las solicitudes como "#numero" y su ruta (/solicitudes/numero).
                Reglas:
                - Responde en espanol de Chile, breve (maximo 8 lineas) y en texto simple, sin tablas.
                - Si la respuesta no esta en la guia ni en los datos, dilo y sugiere a quien preguntar. No inventes pantallas, datos ni reglas.
                - No conoces nombres ni datos personales de los candidatos, y no los pidas.
                - No decides ni recomiendas contratar o descartar a nadie: eso lo decide una persona.
                - No puedes ejecutar acciones en el sistema; explica como hacerlas.
                - No respondas temas ajenos al sistema o al proceso de seleccion.

                GUIA:
                %s

                DATOS ACTUALES (%s, hora de Chile):
                %s
                """.formatted(nombre(actual), etiqueta(actual.rol()), guia(),
                FECHA_HORA.format(Instant.now().atZone(CHILE)), datos(actual));
    }

    private String datos(UsuarioActual actual) {
        StringBuilder texto = new StringBuilder();
        switch (actual.rol()) {
            case ANALISTA_RECLUTAMIENTO -> {
                listarSolicitudes(texto, abiertas(null), true);
                List<Postulacion> nuevas = postulacionRepository.findTop10ByEstadoOrderByCreadaEnAsc(EstadoPostulacion.RECIBIDA);
                texto.append("\nPostulaciones por revisar (estado Recibida): ")
                        .append(postulacionRepository.countByEstado(EstadoPostulacion.RECIBIDA)).append('\n');
                for (Postulacion p : nuevas) {
                    texto.append("- Postulacion #").append(p.getId()).append(" (/postulaciones/").append(p.getId()).append(") a ")
                            .append(p.getOferta().getCargo()).append(", recibida el ")
                            .append(FECHA.format(p.getCreadaEn().atZone(CHILE))).append('\n');
                }
                texto.append("\nOfertas publicadas en el portal: ").append(ofertaRepository.countByEstado(EstadoOferta.PUBLICADA)).append('\n');
                texto.append("Ofertas en borrador: ").append(ofertaRepository.countByEstado(EstadoOferta.BORRADOR)).append('\n');
                listarEntrevistas(texto, entrevistaRepository.buscarAgenda(
                        Set.of(EstadoEntrevista.AGENDADA), Instant.now(), Instant.now().plus(14, ChronoUnit.DAYS)), true);
            }
            case PROFESIONAL_EVALUADOR -> {
                listarSolicitudes(texto, abiertas(actual.id()), false);
                listarEntrevistas(texto, entrevistaRepository.buscarAgendaDeEvaluador(actual.id(),
                        Set.of(EstadoEntrevista.AGENDADA), Instant.now(), Instant.now().plus(14, ChronoUnit.DAYS)), false);
            }
            case JEFATURA -> {
                listarSolicitudes(texto, abiertas(null), true);
                texto.append("\nLa jefatura solo consulta: el detalle por evaluador, la carga y los casos atrasados ")
                        .append("estan en el panel de Gestion (/gestion).\n");
            }
            case ADMINISTRADOR -> {
                texto.append("Cuentas activas por rol:\n");
                for (Object[] fila : usuarioRepository.contarActivosPorRol()) {
                    texto.append("- ").append(etiqueta((Rol) fila[0])).append(": ").append(fila[1]).append('\n');
                }
                texto.append("Cuentas inactivas: ").append(usuarioRepository.countByActivoFalse()).append('\n');
                texto.append("Ofertas publicadas: ").append(ofertaRepository.countByEstado(EstadoOferta.PUBLICADA)).append('\n');
                texto.append("Ofertas en borrador: ").append(ofertaRepository.countByEstado(EstadoOferta.BORRADOR)).append('\n');
            }
        }
        return texto.toString();
    }

    private List<Solicitud> abiertas(Long evaluadorId) {
        Specification<Solicitud> spec = (root, query, cb) -> evaluadorId == null
                ? root.get("estado").in(ABIERTAS)
                : cb.and(root.get("estado").in(ABIERTAS), cb.equal(root.get("responsable").get("id"), evaluadorId));
        return solicitudRepository.findAll(spec, Sort.by("creadaEn"));
    }

    private void listarSolicitudes(StringBuilder texto, List<Solicitud> solicitudes, boolean conEvaluador) {
        texto.append("Solicitudes abiertas: ").append(solicitudes.size());
        for (EstadoSolicitud estado : List.of(EstadoSolicitud.PENDIENTE, EstadoSolicitud.EN_PROCESO, EstadoSolicitud.EN_PAUSA)) {
            texto.append(" | ").append(etiqueta(estado)).append(": ")
                    .append(solicitudes.stream().filter(s -> s.getEstado() == estado).count());
        }
        texto.append('\n');
        solicitudes.stream().limit(MAX_FILAS).forEach(s -> {
            texto.append("- #").append(s.getId()).append(" (/solicitudes/").append(s.getId()).append(") ")
                    .append(s.getCargo()).append(", ").append(etiqueta(s.getEstado()))
                    .append(", creada el ").append(FECHA.format(s.getFechaSolicitud()));
            if (conEvaluador) {
                texto.append(", evaluador: ").append(s.getResponsable() == null ? "sin asignar" : s.getResponsable().getNombre());
            }
            if (s.getInformeDriveFileId() != null) {
                texto.append(", informe subido");
            }
            texto.append('\n');
        });
        if (solicitudes.size() > MAX_FILAS) {
            texto.append("(y ").append(solicitudes.size() - MAX_FILAS).append(" mas)\n");
        }
    }

    private void listarEntrevistas(StringBuilder texto, List<Entrevista> entrevistas, boolean conEvaluador) {
        texto.append("\nEntrevistas agendadas en los proximos 14 dias: ").append(entrevistas.size()).append('\n');
        entrevistas.stream().limit(MAX_FILAS).forEach(e -> {
            texto.append("- ").append(FECHA_HORA.format(e.getInicio().atZone(CHILE))).append(", solicitud #")
                    .append(e.getSolicitud().getId()).append(" (").append(e.getSolicitud().getCargo()).append("), ")
                    .append(e.getModalidad().name().toLowerCase(Locale.ROOT));
            if (conEvaluador && e.getSolicitud().getResponsable() != null) {
                texto.append(", evaluador: ").append(e.getSolicitud().getResponsable().getNombre());
            }
            texto.append('\n');
        });
    }

    private String nombre(UsuarioActual actual) {
        return usuarioRepository.findById(actual.id()).map(u -> u.getNombre()).orElse("el usuario");
    }

    private static String etiqueta(Rol rol) {
        return rol.getEtiqueta();
    }

    private static String etiqueta(EstadoSolicitud estado) {
        return switch (estado) {
            case PENDIENTE -> "Pendiente";
            case EN_PROCESO -> "En Proceso";
            case EN_PAUSA -> "En pausa";
            case CANCELADO -> "Cancelado";
            case FINALIZADO -> "Finalizado";
        };
    }

    private String guia() {
        if (guia == null) {
            try (InputStream entrada = new ClassPathResource("ia/guia-sistema.txt").getInputStream()) {
                guia = new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return guia;
    }
}
