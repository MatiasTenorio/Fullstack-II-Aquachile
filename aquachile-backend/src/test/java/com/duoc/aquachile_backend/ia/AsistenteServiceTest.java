package com.duoc.aquachile_backend.ia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.duoc.aquachile_backend.auth.Rol;
import com.duoc.aquachile_backend.auth.Usuario;
import com.duoc.aquachile_backend.auth.UsuarioActual;
import com.duoc.aquachile_backend.auth.UsuarioRepository;
import com.duoc.aquachile_backend.candidatos.Candidato;
import com.duoc.aquachile_backend.entrevista.Entrevista;
import com.duoc.aquachile_backend.entrevista.EntrevistaRepository;
import com.duoc.aquachile_backend.entrevista.Modalidad;
import com.duoc.aquachile_backend.ofertas.EstadoOferta;
import com.duoc.aquachile_backend.ofertas.Oferta;
import com.duoc.aquachile_backend.ofertas.OfertaRepository;
import com.duoc.aquachile_backend.postulaciones.EstadoPostulacion;
import com.duoc.aquachile_backend.postulaciones.Postulacion;
import com.duoc.aquachile_backend.postulaciones.PostulacionRepository;
import com.duoc.aquachile_backend.solicitud.EstadoSolicitud;
import com.duoc.aquachile_backend.solicitud.Solicitud;
import com.duoc.aquachile_backend.solicitud.SolicitudRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.web.server.ResponseStatusException;

/** El asistente arma su contexto con datos del usuario, pero nunca con datos de los candidatos. */
class AsistenteServiceTest {

    private final ClienteIa clienteIa = mock(ClienteIa.class);
    private final SolicitudRepository solicitudRepository = mock(SolicitudRepository.class);
    private final EntrevistaRepository entrevistaRepository = mock(EntrevistaRepository.class);
    private final PostulacionRepository postulacionRepository = mock(PostulacionRepository.class);
    private final OfertaRepository ofertaRepository = mock(OfertaRepository.class);
    private final UsuarioRepository usuarioRepository = mock(UsuarioRepository.class);

    private final AsistenteService servicio = new AsistenteService(clienteIa, solicitudRepository, entrevistaRepository,
            postulacionRepository, ofertaRepository, usuarioRepository);

    private final UsuarioActual analista = new UsuarioActual(1L, "analista@aquachile.test", Rol.ANALISTA_RECLUTAMIENTO);
    private final UsuarioActual evaluador = new UsuarioActual(2L, "evaluador@aquachile.test", Rol.PROFESIONAL_EVALUADOR);
    private final UsuarioActual admin = new UsuarioActual(3L, "admin@aquachile.test", Rol.ADMINISTRADOR);

    private final Usuario evaluadorUsuario = usuario(2L, "Evaluador Prueba");

    @SuppressWarnings("unchecked")
    AsistenteServiceTest() {
        when(usuarioRepository.findById(anyLong())).thenAnswer(i -> Optional.of(usuario(i.getArgument(0), "Usuario " + i.getArgument(0))));
        when(clienteIa.completar(any(), eq(false))).thenReturn("  Tienes la solicitud #10 pendiente.  ");
        List<Solicitud> solicitudes = new ArrayList<>();
        for (long id = 10; id < 28; id++) {
            solicitudes.add(solicitud(id, id == 10 ? EstadoSolicitud.EN_PAUSA : EstadoSolicitud.PENDIENTE, id == 11 ? null : evaluadorUsuario));
        }
        solicitudes.get(2).setInformeDriveFileId("archivo");
        when(solicitudRepository.findAll(any(Specification.class), any(Sort.class))).thenReturn(solicitudes);
    }

    private static Usuario usuario(Long id, String nombre) {
        Usuario u = new Usuario();
        u.setId(id);
        u.setNombre(nombre);
        return u;
    }

    private static Solicitud solicitud(Long id, EstadoSolicitud estado, Usuario responsable) {
        Candidato candidato = new Candidato();
        candidato.setNombre("Camila Rojas");
        Solicitud s = new Solicitud();
        s.setId(id);
        s.setCandidato(candidato);
        s.setCargo("Gruero");
        s.setEstado(estado);
        s.setFechaSolicitud(LocalDate.of(2026, 11, 20));
        s.setResponsable(responsable);
        return s;
    }

    private Entrevista entrevista() {
        Entrevista e = new Entrevista();
        e.setSolicitud(solicitud(10L, EstadoSolicitud.EN_PROCESO, evaluadorUsuario));
        e.setInicio(Instant.now().plus(1, ChronoUnit.DAYS));
        e.setModalidad(Modalidad.ONLINE);
        return e;
    }

    private static AsistenteRequest pregunta(String texto) {
        return new AsistenteRequest(List.of(new MensajeChat("usuario", texto)));
    }

    @Test
    @SuppressWarnings("unchecked")
    void respondeConLaConversacionYElContexto() {
        AsistenteRequest pedido = new AsistenteRequest(List.of(
                new MensajeChat("usuario", "Hola"),
                new MensajeChat("asistente", "Hola, ¿en qué te ayudo?"),
                new MensajeChat("usuario", "¿Qué tengo pendiente?")));

        AsistenteResponse respuesta = servicio.responder(pedido, evaluador);

        assertThat(respuesta.respuesta()).isEqualTo("Tienes la solicitud #10 pendiente.");
        ArgumentCaptor<List<MensajeIa>> mensajes = ArgumentCaptor.forClass(List.class);
        verify(clienteIa).completar(mensajes.capture(), eq(false));
        assertThat(mensajes.getValue()).extracting(MensajeIa::role).containsExactly("system", "user", "assistant", "user");
        assertThat(mensajes.getValue().get(0).content()).contains("Ayudas a Usuario 2", "Profesional Evaluador", "GUIA DEL SISTEMA");
    }

    @Test
    void elUltimoMensajeDebeSerUnaPregunta() {
        AsistenteRequest pedido = new AsistenteRequest(List.of(new MensajeChat("asistente", "Hola")));

        assertThatThrownBy(() -> servicio.responder(pedido, analista)).isInstanceOf(ResponseStatusException.class);
        verify(clienteIa, never()).completar(any(), eq(false));
    }

    @Test
    void elAnalistaVeSolicitudesPostulacionesYOfertasSinNombresDeCandidatos() {
        Postulacion p = new Postulacion();
        p.setId(5L);
        Oferta oferta = new Oferta();
        oferta.setCargo("Analista de Sistemas");
        p.setOferta(oferta);
        p.setCreadaEn(Instant.parse("2026-11-29T12:00:00Z"));
        when(postulacionRepository.findTop10ByEstadoOrderByCreadaEnAsc(EstadoPostulacion.RECIBIDA)).thenReturn(List.of(p));
        when(postulacionRepository.countByEstado(EstadoPostulacion.RECIBIDA)).thenReturn(1L);
        when(ofertaRepository.countByEstado(EstadoOferta.PUBLICADA)).thenReturn(2L);
        when(entrevistaRepository.buscarAgenda(any(), any(), any())).thenReturn(List.of(entrevista()));

        String contexto = servicio.instrucciones(analista);

        assertThat(contexto).contains("Solicitudes abiertas: 18 | Pendiente: 17 | En Proceso: 0 | En pausa: 1",
                "#10 (/solicitudes/10) Gruero, En pausa, creada el 20-11-2026, evaluador: Evaluador Prueba",
                "evaluador: sin asignar", "informe subido", "(y 3 mas)",
                "Postulacion #5 (/postulaciones/5) a Analista de Sistemas, recibida el 29-11-2026",
                "Ofertas publicadas en el portal: 2", "Entrevistas agendadas en los proximos 14 dias: 1", "online")
                .doesNotContain("Camila", "Rojas");
    }

    @Test
    void elEvaluadorSoloVeLoSuyo() {
        when(entrevistaRepository.buscarAgendaDeEvaluador(eq(2L), any(), any(), any())).thenReturn(List.of(entrevista()));

        String contexto = servicio.instrucciones(evaluador);

        assertThat(contexto).contains("Solicitudes abiertas: 18", "solicitud #10 (Gruero), online")
                .doesNotContain("Camila", "evaluador: Evaluador Prueba", "Postulaciones por revisar");
        verify(entrevistaRepository, never()).buscarAgenda(any(), any(), any());
    }

    @Test
    void elAdministradorVeLasCuentas() {
        List<Object[]> filas = new ArrayList<>();
        filas.add(new Object[] {Rol.ANALISTA_RECLUTAMIENTO, 2L});
        when(usuarioRepository.contarActivosPorRol()).thenReturn(filas);
        when(usuarioRepository.countByActivoFalse()).thenReturn(1L);

        String contexto = servicio.instrucciones(admin);

        assertThat(contexto).contains("- Analista de Reclutamiento: 2", "Cuentas inactivas: 1", "Ofertas publicadas: 0")
                .doesNotContain("Solicitudes abiertas");
        assertThat(servicio.responder(pregunta("¿Cuántos usuarios hay?"), admin).respuesta()).isNotBlank();
    }
}
