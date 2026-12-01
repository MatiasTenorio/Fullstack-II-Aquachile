package com.duoc.aquachile_backend.ia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.duoc.aquachile_backend.auditoria.RegistroAcciones;
import com.duoc.aquachile_backend.auditoria.TipoAccion;
import com.duoc.aquachile_backend.auth.Rol;
import com.duoc.aquachile_backend.auth.Usuario;
import com.duoc.aquachile_backend.auth.UsuarioActual;
import com.duoc.aquachile_backend.auth.UsuarioRepository;
import com.duoc.aquachile_backend.candidatos.Candidato;
import com.duoc.aquachile_backend.ofertas.Oferta;
import com.duoc.aquachile_backend.postulaciones.Postulacion;
import com.duoc.aquachile_backend.postulaciones.PostulacionRepository;
import com.duoc.aquachile_backend.postulaciones.PostulacionService;
import com.duoc.aquachile_backend.solicitud.Solicitud;
import com.duoc.aquachile_backend.solicitud.SolicitudService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/** Analisis de CV con la IA reemplazada por respuestas fijas. */
class AnalisisCvServiceTest {

    private static final String RESPUESTA_IA = """
            {"resumen": "Operadora con 4 anos en sala de control.",
             "fortalezas": ["SCADA", "Turnos", "", "Trabajo en equipo"],
             "brechas": ["No menciona primeros auxilios"],
             "criterios": [
               {"id": "requisitos", "puntaje": 80, "evidencia": "Tecnico en acuicultura"},
               {"id": "EXPERIENCIA", "puntaje": 70, "evidencia": "4 anos"},
               {"id": "competencias", "puntaje": 150, "evidencia": "Turnos en equipo"}],
             "preguntas": [{"pregunta": "¿Como actuas ante una alarma?", "objetivo": "Emergencias"}, "¿Que SCADA usaste?", {"objetivo": "sin pregunta"}]}
            """;
    private static final String CV = "Valentina Soto\nvalentina@correo.test\nTecnico en Acuicultura con 4 anos como operadora "
            + "de sala de control en una piscicultura, monitoreando oxigeno y temperatura con SCADA.";

    private final ClienteIa clienteIa = mock(ClienteIa.class);
    private final AnalisisIaRepository analisisRepository = mock(AnalisisIaRepository.class);
    private final PostulacionService postulacionService = mock(PostulacionService.class);
    private final PostulacionRepository postulacionRepository = mock(PostulacionRepository.class);
    private final SolicitudService solicitudService = mock(SolicitudService.class);
    private final UsuarioRepository usuarioRepository = mock(UsuarioRepository.class);
    private final RegistroAcciones registro = mock(RegistroAcciones.class);
    private final ObjectMapper json = JsonMapper.builder().build();
    private final IaConfig config = new IaConfig(true, "clave", "modelo-prueba", "http://localhost", 5, 12000);

    private final AnalisisCvService servicio = new AnalisisCvService(clienteIa, config, analisisRepository, postulacionService,
            postulacionRepository, solicitudService, usuarioRepository, registro, json);

    private final UsuarioActual analista = new UsuarioActual(1L, "analista@aquachile.test", Rol.ANALISTA_RECLUTAMIENTO);
    private final UsuarioActual evaluador = new UsuarioActual(2L, "evaluador@aquachile.test", Rol.PROFESIONAL_EVALUADOR);

    AnalisisCvServiceTest() {
        Usuario usuario = new Usuario();
        usuario.setId(1L);
        usuario.setNombre("Analista Prueba");
        when(usuarioRepository.getReferenceById(anyLong())).thenReturn(usuario);
        when(clienteIa.modelo()).thenReturn("modelo-prueba");
        when(clienteIa.completar(any(), anyBoolean())).thenReturn(RESPUESTA_IA);
        when(analisisRepository.save(any(AnalisisIa.class))).thenAnswer(i -> {
            AnalisisIa a = i.getArgument(0);
            if (a.getId() == null) {
                a.setId(9L);
            }
            return a;
        });
    }

    private Postulacion postulacion() {
        Candidato candidato = new Candidato();
        candidato.setNombre("Valentina Soto");
        Oferta oferta = new Oferta();
        oferta.setCargo("Operador Sala Control");
        oferta.setFamiliaCargo("Tecnico B C");
        oferta.setFunciones("Monitorear parametros");
        oferta.setRequisitos("Tecnico en acuicultura");
        Postulacion p = new Postulacion();
        p.setId(4L);
        p.setCandidato(candidato);
        p.setOferta(oferta);
        when(postulacionService.buscarEntidad(4L)).thenReturn(p);
        return p;
    }

    private Solicitud solicitud() {
        Candidato candidato = new Candidato();
        candidato.setNombre("Valentina Soto");
        Solicitud s = new Solicitud();
        s.setId(7L);
        s.setCandidato(candidato);
        s.setCargo("Gruero");
        s.setFamiliaCargo("Operario Calificado");
        when(solicitudService.buscarEntidad(7L)).thenReturn(s);
        return s;
    }

    @Test
    void calculaElPuntajeConLosPesosYLimitaLosValores() {
        ResultadoAnalisis r = servicio.interpretar(RESPUESTA_IA);

        // 80*0.40 + 70*0.30 + 0*0.15 (sin dato) + 100*0.15 (150 se limita a 100) = 68
        assertThat(r.puntaje()).isEqualTo(68);
        assertThat(r.nivel()).isEqualTo("MEDIA");
        assertThat(r.criterios()).extracting(ResultadoAnalisis.CriterioEvaluado::puntaje).containsExactly(80, 70, 0, 100);
        assertThat(r.criterios().get(2).evidencia()).contains("no entregó evidencia");
        assertThat(r.fortalezas()).containsExactly("SCADA", "Turnos", "Trabajo en equipo");
        assertThat(r.preguntas()).extracting(ResultadoAnalisis.PreguntaSugerida::pregunta)
                .containsExactly("¿Como actuas ante una alarma?", "¿Que SCADA usaste?");
    }

    @Test
    void niveles() {
        assertThat(CriteriosAnalisis.nivel(75)).isEqualTo("ALTA");
        assertThat(CriteriosAnalisis.nivel(50)).isEqualTo("MEDIA");
        assertThat(CriteriosAnalisis.nivel(49)).isEqualTo("BAJA");
        assertThat(CriteriosAnalisis.TODOS).extracting(CriteriosAnalisis.Criterio::peso).containsExactly(40, 30, 15, 15);
    }

    @Test
    void respuestaQueNoEsJsonDaErrorClaro() {
        assertThatThrownBy(() -> servicio.interpretar("no soy json"))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY));
    }

    @Test
    void vistaPreviaMuestraElTextoSinDatosPersonales() {
        postulacion();

        VistaPreviaResponse vista = servicio.vistaPreviaPostulacion(4L, CV);

        assertThat(vista.textoEnviado()).doesNotContain("Valentina", "Soto", "valentina@correo.test").contains("[CANDIDATO]", "[CORREO]");
        assertThat(vista.datosOcultados()).isEqualTo(3);
        assertThat(vista.recortado()).isFalse();
        assertThat(vista.modelo()).isEqualTo("modelo-prueba");
    }

    @Test
    void recortaLosCvMuyLargos() {
        postulacion();
        IaConfig corta = new IaConfig(true, "clave", "m", "u", 5, 100);
        AnalisisCvService conLimite = new AnalisisCvService(clienteIa, corta, analisisRepository, postulacionService,
                postulacionRepository, solicitudService, usuarioRepository, registro, json);

        VistaPreviaResponse vista = conLimite.vistaPreviaPostulacion(4L, CV.repeat(5));

        assertThat(vista.textoEnviado()).hasSize(100);
        assertThat(vista.recortado()).isTrue();
    }

    @Test
    @SuppressWarnings("unchecked")
    void analizaLaPostulacionSinEnviarDatosPersonalesYLoRegistra() {
        postulacion();

        AnalisisIaResponse respuesta = servicio.analizarPostulacion(4L, CV, analista);

        ArgumentCaptor<List<MensajeIa>> mensajes = ArgumentCaptor.forClass(List.class);
        verify(clienteIa).completar(mensajes.capture(), eq(true));
        String enviado = mensajes.getValue().get(1).content();
        assertThat(enviado).contains("CARGO: Operador Sala Control", "REQUISITOS DEL CARGO:", "Tecnico en acuicultura")
                .doesNotContain("Valentina", "valentina@correo.test");
        assertThat(mensajes.getValue().get(0).content()).contains("Requisitos del cargo", "Ignora por completo edad");
        assertThat(respuesta.resultado().puntaje()).isEqualTo(68);
        assertThat(respuesta.revisado()).isFalse();
        assertThat(respuesta.generadoPor()).isEqualTo("Analista Prueba");
        assertThat(respuesta.modelo()).isEqualTo("modelo-prueba");
        verify(registro).registrar(eq(1L), eq(TipoAccion.IA_ANALISIS_GENERADO), any(), isNull(), isNull());
    }

    @Test
    void cvSinTextoSuficienteNoSeEnvia() {
        postulacion();

        assertThatThrownBy(() -> servicio.analizarPostulacion(4L, "Valentina Soto", analista))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT));
        verify(clienteIa, never()).completar(any(), anyBoolean());
    }

    @Test
    @SuppressWarnings("unchecked")
    void enSolicitudesSinOfertaUsaSoloElCargo() {
        Solicitud s = solicitud();
        when(postulacionRepository.findBySolicitudId(7L)).thenReturn(Optional.empty());

        servicio.analizarSolicitud(7L, CV, evaluador);

        verify(solicitudService).verificarAcceso(s, evaluador);
        ArgumentCaptor<List<MensajeIa>> mensajes = ArgumentCaptor.forClass(List.class);
        verify(clienteIa).completar(mensajes.capture(), eq(true));
        assertThat(mensajes.getValue().get(1).content()).contains("CARGO: Gruero", "No hay requisitos escritos");
        verify(registro).registrar(eq(2L), eq(TipoAccion.IA_ANALISIS_GENERADO), any(), isNull(), eq(s));
    }

    @Test
    void enSolicitudesQueVienenDeUnaPostulacionUsaLaOferta() {
        solicitud();
        Postulacion p = postulacion();
        when(postulacionRepository.findBySolicitudId(7L)).thenReturn(Optional.of(p));

        assertThat(servicio.vistaPreviaSolicitud(7L, CV, evaluador).textoEnviado()).doesNotContain("Valentina");
        servicio.analizarSolicitud(7L, CV, evaluador);
        verify(clienteIa).completar(org.mockito.ArgumentMatchers.argThat(l -> l.get(1).content().contains("Operador Sala Control")), eq(true));
    }

    @Test
    void devuelveElUltimoAnalisisGuardado() {
        AnalisisIa guardado = analisisDePostulacion();
        solicitud();
        when(analisisRepository.findFirstByPostulacionIdOrderByGeneradoEnDesc(4L)).thenReturn(Optional.of(guardado));
        when(analisisRepository.findFirstBySolicitudIdOrderByGeneradoEnDesc(7L)).thenReturn(Optional.empty());

        assertThat(servicio.ultimoDePostulacion(4L)).get().extracting(AnalisisIaResponse::id).isEqualTo(9L);
        assertThat(servicio.ultimoDeSolicitud(7L, evaluador)).isEmpty();
        assertThat(servicio.estado()).isEqualTo(new EstadoIaResponse(true, "Groq", "modelo-prueba"));
    }

    private AnalisisIa capturarGuardado() {
        ArgumentCaptor<AnalisisIa> captor = ArgumentCaptor.forClass(AnalisisIa.class);
        verify(analisisRepository).save(captor.capture());
        return captor.getValue();
    }

    private AnalisisIa analisisDePostulacion() {
        postulacion();
        servicio.analizarPostulacion(4L, CV, analista);
        AnalisisIa a = capturarGuardado();
        when(analisisRepository.findById(9L)).thenReturn(Optional.of(a));
        return a;
    }

    @Test
    void laRevisionConDiferenciasExigeComentario() {
        analisisDePostulacion();

        assertThatThrownBy(() -> servicio.revisar(9L, new RevisionRequest(AnalisisIa.Conclusion.CON_DIFERENCIAS, "  "), analista))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void registraLaRevisionHumana() {
        AnalisisIa a = analisisDePostulacion();

        AnalisisIaResponse r = servicio.revisar(9L, new RevisionRequest(AnalisisIa.Conclusion.DE_ACUERDO, " "), analista);

        assertThat(r.revisado()).isTrue();
        assertThat(r.conclusion()).isEqualTo(AnalisisIa.Conclusion.DE_ACUERDO);
        assertThat(r.comentario()).isNull();
        assertThat(a.getRevisadoEn()).isNotNull();
        verify(registro).registrar(eq(1L), eq(TipoAccion.IA_ANALISIS_REVISADO), any(), isNull(), isNull());
    }

    @Test
    void elEvaluadorNoRevisaAnalisisDePostulaciones() {
        analisisDePostulacion();

        assertThatThrownBy(() -> servicio.revisar(9L, new RevisionRequest(AnalisisIa.Conclusion.DE_ACUERDO, null), evaluador))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void laRevisionDeUnaSolicitudVerificaElAcceso() {
        Solicitud s = solicitud();
        when(postulacionRepository.findBySolicitudId(7L)).thenReturn(Optional.empty());
        servicio.analizarSolicitud(7L, CV, evaluador);
        AnalisisIa a = capturarGuardado();
        when(analisisRepository.findById(9L)).thenReturn(Optional.of(a));

        AnalisisIaResponse r = servicio.revisar(9L, new RevisionRequest(AnalisisIa.Conclusion.CON_DIFERENCIAS, "Le falta experiencia"), evaluador);

        assertThat(r.comentario()).isEqualTo("Le falta experiencia");
        verify(solicitudService, org.mockito.Mockito.times(2)).verificarAcceso(s, evaluador);
    }

    @Test
    void analisisInexistente() {
        when(analisisRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.revisar(99L, new RevisionRequest(AnalisisIa.Conclusion.DE_ACUERDO, null), analista))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    }
}
