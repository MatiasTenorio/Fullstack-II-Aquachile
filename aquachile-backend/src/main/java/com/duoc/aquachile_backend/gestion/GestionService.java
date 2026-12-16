package com.duoc.aquachile_backend.gestion;

import com.duoc.aquachile_backend.auth.Rol;
import com.duoc.aquachile_backend.auth.Usuario;
import com.duoc.aquachile_backend.auth.UsuarioRepository;
import com.duoc.aquachile_backend.entrevista.Entrevista;
import com.duoc.aquachile_backend.entrevista.EntrevistaRepository;
import com.duoc.aquachile_backend.entrevista.EstadoEntrevista;
import com.duoc.aquachile_backend.postulaciones.EstadoPostulacion;
import com.duoc.aquachile_backend.postulaciones.Postulacion;
import com.duoc.aquachile_backend.postulaciones.PostulacionRepository;
import com.duoc.aquachile_backend.solicitud.EstadoSolicitud;
import com.duoc.aquachile_backend.solicitud.Plazos;
import com.duoc.aquachile_backend.solicitud.ResultadoGeneral;
import com.duoc.aquachile_backend.solicitud.Solicitud;
import com.duoc.aquachile_backend.solicitud.SolicitudRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Calcula los indicadores del panel de gestion a partir de los datos persistidos. */
@Service
@RequiredArgsConstructor
public class GestionService {

    private final SolicitudRepository solicitudRepository;
    private final PostulacionRepository postulacionRepository;
    private final EntrevistaRepository entrevistaRepository;
    private final UsuarioRepository usuarioRepository;

    /**
     * evaluadorId: solo las solicitudes de ese evaluador. desde/hasta: por fecha de la solicitud
     * (y de la postulacion), ambos incluidos. Todos opcionales.
     */
    @Transactional(readOnly = true)
    public GestionResponse indicadores(Long evaluadorId, LocalDate desde, LocalDate hasta) {
        if (desde != null && hasta != null && hasta.isBefore(desde)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La fecha final no puede ser anterior a la inicial");
        }
        List<Solicitud> solicitudes = solicitudRepository.findAll().stream()
                .filter(s -> evaluadorId == null || (s.getResponsable() != null && evaluadorId.equals(s.getResponsable().getId())))
                .filter(s -> enRango(s.getFechaSolicitud(), desde, hasta))
                .toList();
        List<Postulacion> postulaciones = postulacionRepository.findAll().stream()
                .filter(p -> enRango(LocalDate.ofInstant(p.getCreadaEn(), Plazos.ZONA), desde, hasta))
                .toList();
        Instant ahora = Instant.now();
        List<Entrevista> agendadas = entrevistaRepository.findAll().stream()
                .filter(e -> e.getEstado() == EstadoEntrevista.AGENDADA && e.getFin().isAfter(ahora))
                .filter(e -> solicitudes.contains(e.getSolicitud()))
                .toList();

        Map<String, Long> porEstado = new LinkedHashMap<>();
        for (EstadoSolicitud estado : EstadoSolicitud.values()) {
            porEstado.put(estado.name(), solicitudes.stream().filter(s -> s.getEstado() == estado).count());
        }
        Map<String, Long> postulacionesPorEstado = new LinkedHashMap<>();
        for (EstadoPostulacion estado : EstadoPostulacion.values()) {
            postulacionesPorEstado.put(estado.name(), postulaciones.stream().filter(p -> p.getEstado() == estado).count());
        }
        Map<String, Long> resultados = new LinkedHashMap<>();
        for (ResultadoGeneral r : ResultadoGeneral.values()) {
            resultados.put(r.getEtiqueta(), solicitudes.stream().filter(s -> s.getResultadoGeneral() == r).count());
        }

        List<GestionResponse.Atrasada> atrasadas = solicitudes.stream()
                .filter(Plazos::atrasada)
                .sorted(Comparator.comparing(Plazos::diasDeAtraso).reversed())
                .map(s -> new GestionResponse.Atrasada(s.getId(), s.getCandidato().getNombre(), s.getCargo(),
                        s.getResponsable() != null ? s.getResponsable().getNombre() : null, s.getEstado().name(),
                        s.getFechaSolicitud(), Plazos.plazo(s), Plazos.diasDeAtraso(s)))
                .toList();

        Double promedio = solicitudes.stream()
                .filter(s -> s.getEstado() == EstadoSolicitud.FINALIZADO && s.getCerradaEn() != null && s.getCreadaEn() != null)
                .mapToDouble(s -> Duration.between(s.getCreadaEn(), s.getCerradaEn()).toHours() / 24.0)
                .average().stream().boxed().findFirst()
                .map(d -> Math.round(d * 10) / 10.0).orElse(null);

        GestionResponse.Totales totales = new GestionResponse.Totales(postulaciones.size(), solicitudes.size(),
                porEstado.get("PENDIENTE"), porEstado.get("EN_PROCESO"), porEstado.get("EN_PAUSA"),
                porEstado.get("FINALIZADO"), porEstado.get("CANCELADO"), agendadas.size(), atrasadas.size(), promedio);

        return new GestionResponse(totales, porEstado, postulacionesPorEstado, resultados,
                cargaPorEvaluador(solicitudes, agendadas, evaluadorId), atrasadas, porMes(solicitudes), Plazos.DIAS);
    }

    private List<GestionResponse.CargaEvaluador> cargaPorEvaluador(List<Solicitud> solicitudes, List<Entrevista> agendadas,
                                                                  Long evaluadorId) {
        List<GestionResponse.CargaEvaluador> carga = new ArrayList<>();
        for (Usuario evaluador : usuarioRepository.findByRolAndActivoTrueOrderByNombreAsc(Rol.PROFESIONAL_EVALUADOR)) {
            if (evaluadorId != null && !evaluadorId.equals(evaluador.getId())) {
                continue;
            }
            List<Solicitud> suyas = solicitudes.stream()
                    .filter(s -> s.getResponsable() != null && Objects.equals(s.getResponsable().getId(), evaluador.getId()))
                    .toList();
            long pendientes = contar(suyas, EstadoSolicitud.PENDIENTE);
            long enProceso = contar(suyas, EstadoSolicitud.EN_PROCESO);
            long enPausa = contar(suyas, EstadoSolicitud.EN_PAUSA);
            long entrevistas = agendadas.stream().filter(e -> suyas.contains(e.getSolicitud())).count();
            carga.add(new GestionResponse.CargaEvaluador(evaluador.getId(), evaluador.getNombre(), pendientes, enProceso,
                    enPausa, contar(suyas, EstadoSolicitud.FINALIZADO), suyas.stream().filter(Plazos::atrasada).count(),
                    entrevistas, pendientes + enProceso + enPausa));
        }
        carga.sort(Comparator.comparing(GestionResponse.CargaEvaluador::abiertas).reversed());
        return carga;
    }

    /** Ultimos 6 meses: solicitudes creadas y finalizadas en cada uno. */
    private List<GestionResponse.Mes> porMes(List<Solicitud> solicitudes) {
        YearMonth actual = YearMonth.now(Plazos.ZONA);
        TreeMap<YearMonth, long[]> meses = new TreeMap<>();
        for (int i = 5; i >= 0; i--) {
            meses.put(actual.minusMonths(i), new long[2]);
        }
        for (Solicitud s : solicitudes) {
            long[] creadas = s.getFechaSolicitud() != null ? meses.get(YearMonth.from(s.getFechaSolicitud())) : null;
            if (creadas != null) {
                creadas[0]++;
            }
            if (s.getEstado() == EstadoSolicitud.FINALIZADO && s.getCerradaEn() != null) {
                long[] finalizadas = meses.get(YearMonth.from(LocalDate.ofInstant(s.getCerradaEn(), Plazos.ZONA)));
                if (finalizadas != null) {
                    finalizadas[1]++;
                }
            }
        }
        return meses.entrySet().stream()
                .map(e -> new GestionResponse.Mes(e.getKey().toString(), e.getValue()[0], e.getValue()[1]))
                .toList();
    }

    private static long contar(List<Solicitud> solicitudes, EstadoSolicitud estado) {
        return solicitudes.stream().filter(s -> s.getEstado() == estado).count();
    }

    private static boolean enRango(LocalDate fecha, LocalDate desde, LocalDate hasta) {
        if (fecha == null) {
            return desde == null && hasta == null;
        }
        return (desde == null || !fecha.isBefore(desde)) && (hasta == null || !fecha.isAfter(hasta));
    }
}
