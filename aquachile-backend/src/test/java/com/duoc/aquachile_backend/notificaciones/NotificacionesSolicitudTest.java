package com.duoc.aquachile_backend.notificaciones;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.duoc.aquachile_backend.auth.Rol;
import com.duoc.aquachile_backend.auth.Usuario;
import com.duoc.aquachile_backend.auth.UsuarioRepository;
import com.duoc.aquachile_backend.correo.CorreoPrueba;
import com.duoc.aquachile_backend.correo.CorreoPrueba.Enviado;
import com.duoc.aquachile_backend.correo.TipoCorreo;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Correos de cada evento del proceso, sin Spring ni base de datos: el envio se reemplaza por una lista. */
class NotificacionesSolicitudTest {

    private final CorreoPrueba correo = new CorreoPrueba();
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final NotificacionesSolicitud notificaciones =
            new NotificacionesSolicitud(correo.servicio(true, null), usuarios, "http://localhost:5173");

    private final DatosSolicitudCorreo datos = new DatosSolicitudCorreo(12L, "Ana Pérez", "Gruero", "Operario Calificado",
            "Analista Uno", "analista@empresa.cl", "Evaluador Dos", "evaluador@empresa.cl");

    private List<String> destinatarios() {
        return correo.enviados.stream().map(Enviado::para).toList();
    }

    private static Usuario analista(String nombre, String email) {
        Usuario u = new Usuario();
        u.setNombre(nombre);
        u.setEmail(email);
        u.setRol(Rol.ANALISTA_RECLUTAMIENTO);
        return u;
    }

    @Test
    void alCrearAvisaAlAnalistaYAlEvaluador() {
        notificaciones.solicitudCreada(new SolicitudCreadaEvento(datos));

        assertThat(destinatarios()).containsExactly("analista@empresa.cl", "evaluador@empresa.cl");
        assertThat(correo.enviados.get(0).asunto()).isEqualTo("Solicitud #12 creada - AquaChile");
        assertThat(correo.enviados.get(0).texto()).contains("Ana Pérez", "Evaluador Dos", "http://localhost:5173/solicitudes/12");
        assertThat(correo.enviados.get(1).asunto()).isEqualTo("Se te asignó la solicitud #12 - AquaChile");
        assertThat(correo.enviados.get(1).texto()).contains("Creada por: Analista Uno", "agendar la entrevista");
    }

    @Test
    void alReasignarAvisaSoloAlEvaluadorNuevo() {
        notificaciones.evaluadorReasignado(new EvaluadorReasignadoEvento(datos, "Analista Tres"));

        assertThat(destinatarios()).containsExactly("evaluador@empresa.cl");
        assertThat(correo.enviados.get(0).texto()).contains("Te la asignó: Analista Tres");
    }

    @Test
    void unaPostulacionConfirmaAlPostulanteYAvisaACadaAnalista() {
        when(usuarios.findByRolAndActivoTrueOrderByNombreAsc(Rol.ANALISTA_RECLUTAMIENTO))
                .thenReturn(List.of(analista("Analista Uno", "a1@empresa.cl"), analista("Analista Dos", "a2@empresa.cl")));

        notificaciones.postulacionRecibida(new PostulacionRecibidaEvento(31L, "Felipe Rojas", "felipe@gmail.com", "Gruero"));

        assertThat(destinatarios()).containsExactly("felipe@gmail.com", "a1@empresa.cl", "a2@empresa.cl");
        assertThat(correo.enviados.get(0).texto()).contains("Recibimos tu postulación N° 31", "Gruero");
        assertThat(correo.enviados.get(1).asunto()).isEqualTo("Nueva postulación N° 31 - AquaChile");
        assertThat(correo.enviados.get(1).texto()).contains("Felipe Rojas", "http://localhost:5173/postulaciones/31");
        assertThat(correo.registros).extracting(r -> r.getTipo())
                .containsExactly(TipoCorreo.POSTULACION_RECIBIDA, TipoCorreo.POSTULACION_NUEVA, TipoCorreo.POSTULACION_NUEVA);
    }

    @Test
    void elDescarteSeComunicaConRespetoYSinElMotivoInterno() {
        notificaciones.postulacionDescartada(new PostulacionDescartadaEvento("Felipe Rojas", "felipe@gmail.com", "Gruero"));

        assertThat(correo.enviados).singleElement().satisfies(e -> {
            assertThat(e.para()).isEqualTo("felipe@gmail.com");
            assertThat(e.texto()).contains("Gracias por postular", "futuras ofertas", "http://localhost:5173/empleos");
        });
    }

    @Test
    void alFinalizarAvisaAlCandidatoYAlAnalista() {
        notificaciones.solicitudCerrada(new SolicitudCerradaEvento(datos, "ana@gmail.com", true));

        assertThat(destinatarios()).containsExactly("ana@gmail.com", "analista@empresa.cl");
        assertThat(correo.enviados.get(0).texto()).contains("concluyó").doesNotContain("informe");
        assertThat(correo.enviados.get(1).texto()).contains("informe psicolaboral ya está disponible");
    }

    @Test
    void alCancelarInformaElCierreSoloAlCandidato() {
        notificaciones.solicitudCerrada(new SolicitudCerradaEvento(datos, "ana@gmail.com", false));

        assertThat(destinatarios()).containsExactly("ana@gmail.com");
        assertThat(correo.enviados.get(0).asunto()).contains("Actualización de tu proceso");
    }

    @Test
    void avisaAlCandidatoCadaCambioDeSuEntrevista() {
        Instant inicio = Instant.parse("2026-12-18T13:00:00Z");
        Instant fin = Instant.parse("2026-12-18T14:00:00Z");
        notificaciones.entrevista(new EntrevistaEvento(TipoCorreo.ENTREVISTA_AGENDADA, 12L, "Ana Pérez", "ana@gmail.com",
                "Gruero", "Evaluador Dos", inicio, fin, "ONLINE", null, "https://meet.google.com/abc-defg-hij"));
        notificaciones.entrevista(new EntrevistaEvento(TipoCorreo.ENTREVISTA_REPROGRAMADA, 12L, "Ana Pérez", "ana@gmail.com",
                "Gruero", "Evaluador Dos", inicio, fin, "PRESENCIAL", "Planta Calbuco", null));
        notificaciones.entrevista(new EntrevistaEvento(TipoCorreo.ENTREVISTA_REPROGRAMADA, 12L, "Ana Pérez", "ana@gmail.com",
                "Gruero", "Evaluador Dos", inicio, fin, "ONLINE", "https://zoom.test/1", null));
        notificaciones.entrevista(new EntrevistaEvento(TipoCorreo.ENTREVISTA_CANCELADA, 12L, "Ana Pérez", "ana@gmail.com",
                "Gruero", "Evaluador Dos", inicio, fin, "ONLINE", null, null));

        assertThat(destinatarios()).containsOnly("ana@gmail.com");
        assertThat(correo.enviados.get(0).texto()).contains("18-12-2026 10:00 a 11:00", "Google Meet: https://meet.google.com/abc-defg-hij");
        assertThat(correo.enviados.get(1).texto()).contains("Presencial: Planta Calbuco");
        assertThat(correo.enviados.get(2).texto()).contains("Online: https://zoom.test/1");
        assertThat(correo.enviados.get(3).asunto()).isEqualTo("Entrevista cancelada - AquaChile");
    }

    @Test
    void unErrorAlEnviarNoInterrumpeElSegundoAviso() {
        DatosSolicitudCorreo conFalla = new DatosSolicitudCorreo(12L, "Ana Pérez", "Gruero", "Operario Calificado",
                "Analista", "falla@empresa.cl", "Evaluador", "evaluador@empresa.cl");

        notificaciones.solicitudCreada(new SolicitudCreadaEvento(conFalla));

        assertThat(destinatarios()).containsExactly("evaluador@empresa.cl");
        assertThat(correo.registros).hasSize(2);
    }
}
