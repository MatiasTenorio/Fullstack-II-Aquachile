package com.duoc.aquachile_backend.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.duoc.aquachile_backend.auth.Usuario;
import com.duoc.aquachile_backend.entrevista.Entrevista;
import com.duoc.aquachile_backend.entrevista.EntrevistaRepository;
import com.duoc.aquachile_backend.entrevista.EstadoEntrevista;
import com.duoc.aquachile_backend.googlecalendar.CifradorTokens;
import com.duoc.aquachile_backend.googlecalendar.GoogleConexion;
import com.duoc.aquachile_backend.googlecalendar.GoogleConexionRepository;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Conexion con Google Calendar contra un servidor local que imita a Google (tokens, correo de la
 * cuenta, revocacion y eventos). Asi se prueba el flujo completo sin cuentas reales.
 */
class GoogleCalendarTest extends PruebaIntegracion {

    /** Peticiones que recibio el "Google" de prueba, por ejemplo "POST /api/calendars/primary/events". */
    private static final List<String> RECIBIDAS = new CopyOnWriteArrayList<>();
    private static final AtomicBoolean FALLAR_EVENTOS = new AtomicBoolean();
    private static final AtomicInteger EVENTOS = new AtomicInteger();
    /** Respuesta del "Google" de prueba al leer un evento por id; sin entrada responde "{}" (sin cambios). */
    /** Metodo, parametros y cuerpo de cada creacion o cambio de evento (para revisar Meet e invitados). */
    private static final List<String> CUERPOS = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static final java.util.Map<String, String> LECTURAS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final HttpServer GOOGLE = iniciarGoogle();

    @Autowired
    private GoogleConexionRepository conexionRepository;

    @Autowired
    private EntrevistaRepository entrevistaRepository;

    @Autowired
    private com.duoc.aquachile_backend.solicitud.SolicitudRepository solicitudRepository;

    @Autowired
    private CifradorTokens cifrador;

    @DynamicPropertySource
    static void google(DynamicPropertyRegistry propiedades) {
        String base = "http://127.0.0.1:" + GOOGLE.getAddress().getPort();
        propiedades.add("app.google.calendar.enabled", () -> "true");
        propiedades.add("app.google.calendar.client-id", () -> "cliente-prueba");
        propiedades.add("app.google.calendar.client-secret", () -> "secreto-prueba");
        propiedades.add("app.google.calendar.auth-url", () -> base + "/auth");
        propiedades.add("app.google.calendar.token-url", () -> base + "/token");
        propiedades.add("app.google.calendar.userinfo-url", () -> base + "/userinfo");
        propiedades.add("app.google.calendar.revoke-url", () -> base + "/revoke");
        propiedades.add("app.google.calendar.api-url", () -> base + "/api");
    }

    private static HttpServer iniciarGoogle() {
        try {
            HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            servidor.createContext("/", GoogleCalendarTest::atender);
            servidor.start();
            return servidor;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @AfterAll
    static void detener() {
        GOOGLE.stop(0);
    }

    private static void atender(HttpExchange intercambio) throws IOException {
        String metodo = intercambio.getRequestMethod();
        String ruta = intercambio.getRequestURI().getPath();
        String cuerpo = URLDecoder.decode(new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8),
                StandardCharsets.UTF_8);
        RECIBIDAS.add(metodo + " " + ruta);
        if (ruta.startsWith("/api/calendars/primary/events") && !metodo.equals("GET")) {
            CUERPOS.add(metodo + " " + intercambio.getRequestURI().getQuery() + " " + cuerpo);
        }
        if (ruta.equals("/token")) {
            if (cuerpo.contains("refresh_token=revocado")) {
                responder(intercambio, 400, "{\"error\":\"invalid_grant\"}");
            } else if (cuerpo.contains("refresh_token=falla")) {
                responder(intercambio, 500, "{\"error\":\"backend\"}");
            } else if (cuerpo.contains("code=sin-refresh")) {
                responder(intercambio, 200, "{\"access_token\":\"acceso\",\"expires_in\":3600}");
            } else {
                responder(intercambio, 200, "{\"access_token\":\"acceso\",\"refresh_token\":\"refresco\",\"expires_in\":3600}");
            }
        } else if (ruta.equals("/userinfo")) {
            responder(intercambio, 200, "{\"email\":\"evaluador@gmail.test\"}");
        } else if (ruta.equals("/revoke")) {
            responder(intercambio, 200, "{}");
        } else if (ruta.equals("/api/calendars/primary/events") && metodo.equals("POST")) {
            if (FALLAR_EVENTOS.get()) {
                responder(intercambio, 500, "{}");
            } else {
                int n = EVENTOS.incrementAndGet();
                String meet = cuerpo.contains("hangoutsMeet") ? ",\"hangoutLink\":\"https://meet.google.com/aqu-" + n + "\"" : "";
                responder(intercambio, 200, "{\"id\":\"evento-" + n + "\"" + meet + "}");
            }
        } else if (ruta.startsWith("/api/calendars/primary/events/") && metodo.equals("GET")) {
            String lectura = LECTURAS.getOrDefault(ruta.substring(ruta.lastIndexOf('/') + 1), "{}");
            responder(intercambio, lectura.equals("404") ? 404 : lectura.equals("500") ? 500 : 200,
                    lectura.matches("\\d+") ? "{}" : lectura);
        } else if (ruta.equals("/api/calendars/es.cl#holiday@group.v.calendar.google.com/events")) {
            responder(intercambio, FALLAR_EVENTOS.get() ? 500 : 200, """
                    {"items":[
                      {"summary":"Navidad","start":{"date":"2026-12-25"},"end":{"date":"2026-12-26"}},
                      {"summary":"Navidad","start":{"date":"2026-12-25"},"end":{"date":"2026-12-26"}},
                      {"summary":"Hora especial","start":{"dateTime":"2026-12-24T10:00:00-03:00"}}
                    ]}""");
        } else if (ruta.startsWith("/api/calendars/primary/events/")) {
            boolean perdido = ruta.endsWith("/evento-perdido");
            boolean caido = ruta.endsWith("/evento-caido");
            responder(intercambio, perdido ? 410 : caido ? 500 : 200,
                    metodo.equals("PATCH") ? "{\"hangoutLink\":\"https://meet.google.com/aqu-patch\"}" : "{}");
        } else {
            responder(intercambio, 404, "{}");
        }
    }

    private static void responder(HttpExchange intercambio, int estado, String cuerpo) throws IOException {
        byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().add("Content-Type", "application/json");
        intercambio.sendResponseHeaders(estado, bytes.length);
        intercambio.getResponseBody().write(bytes);
        intercambio.close();
    }

    @BeforeEach
    void reiniciar() {
        RECIBIDAS.clear();
        FALLAR_EVENTOS.set(false);
        LECTURAS.clear();
        CUERPOS.clear();
    }

    private String estadoDeAutorizacion(Usuario evaluador) throws Exception {
        String url = leer(mvc.perform(como(evaluador, post("/google/calendar/autorizacion")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url", containsString("client_id=cliente-prueba")))
                .andExpect(jsonPath("$.url", containsString("access_type=offline")))
                .andReturn(), "$.url");
        return UriComponentsBuilder.fromUriString(url).build().getQueryParams().getFirst("state");
    }

    private void callback(String parametros, String resultado) throws Exception {
        mvc.perform(get("/google/calendar/callback?" + parametros))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", endsWith("/dashboard?google=" + resultado)));
    }

    private Usuario evaluadorConectado() throws Exception {
        Usuario evaluador = evaluador();
        callback("code=abc&state=" + estadoDeAutorizacion(evaluador), "conectado");
        return evaluador;
    }

    private static String entrevista(Instant inicio) {
        return "{\"inicio\":\"" + inicio + "\",\"duracionMinutos\":45,\"modalidad\":\"PRESENCIAL\",\"ubicacion\":\"Oficina\"}";
    }

    private static Instant manana(int hora) {
        return Instant.now().plus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS).plus(hora, ChronoUnit.HOURS);
    }

    @Test
    void conectaLaCuentaDeGoogleYLaDesconecta() throws Exception {
        Usuario evaluador = evaluador();
        mvc.perform(como(evaluador, get("/google/calendar/estado")))
                .andExpect(jsonPath("$.habilitado").value(true))
                .andExpect(jsonPath("$.conectado").value(false));

        String estado = estadoDeAutorizacion(evaluador);
        callback("error=access_denied", "cancelado");
        callback("state=" + estado, "error");
        callback("code=abc&state=no-es-un-token", "error");
        callback("code=abc&state=" + token(evaluador).substring(7), "error");   // un token de sesion no sirve
        callback("code=sin-refresh&state=" + estado, "error");

        // Entrevista agendada antes de conectar: no llega a Google, pero se copia sola al conectar
        Long solicitud = crearSolicitud(analista(), evaluador);
        Number entrevistaId = leer(mvc.perform(como(evaluador, post("/solicitudes/" + solicitud + "/entrevistas"))
                        .contentType(MediaType.APPLICATION_JSON).content(entrevista(manana(9))))
                .andExpect(jsonPath("$.entrevistas[0].enGoogleCalendar").value(false))
                .andReturn(), "$.entrevistas[0].id");
        mvc.perform(como(evaluador, post("/google/calendar/sincronizacion")))
                .andExpect(jsonPath("$.copiadas").value(0));
        callback("code=abc&state=" + estado, "conectado");
        assertThat(entrevistaRepository.findById(entrevistaId.longValue()).orElseThrow().getGoogleEventId()).isNotNull();
        assertThat(RECIBIDAS).contains("POST /api/calendars/primary/events");

        mvc.perform(como(evaluador, get("/google/calendar/estado")))
                .andExpect(jsonPath("$.conectado").value(true))
                .andExpect(jsonPath("$.googleEmail").value("evaluador@gmail.test"));
        assertThat(RECIBIDAS).contains("POST /token", "GET /userinfo");

        // Ya no existe la desconexion manual: la conexion se renueva al iniciar sesion
        mvc.perform(como(evaluador, delete("/google/calendar/conexion"))).andExpect(status().is4xxClientError());
        mvc.perform(como(analista(), get("/google/calendar/estado"))).andExpect(status().isForbidden());
    }

    @Test
    void copiaLasEntrevistasAlCalendarioDelEvaluador() throws Exception {
        Usuario evaluador = evaluadorConectado();
        Long id = crearSolicitud(analista(), evaluador);

        Number entrevistaId = leer(mvc.perform(como(evaluador, post("/solicitudes/" + id + "/entrevistas"))
                        .contentType(MediaType.APPLICATION_JSON).content(entrevista(manana(9))))
                .andExpect(jsonPath("$.entrevistas[0].enGoogleCalendar").value(true))
                .andReturn(), "$.entrevistas[0].id");
        assertThat(RECIBIDAS).contains("POST /api/calendars/primary/events");

        mvc.perform(como(evaluador, put("/solicitudes/" + id + "/entrevistas/" + entrevistaId))
                .contentType(MediaType.APPLICATION_JSON).content(entrevista(manana(10)))).andExpect(status().isOk());
        assertThat(RECIBIDAS).anyMatch(r -> r.startsWith("PATCH /api/calendars/primary/events/evento-"));

        // Si el evento ya no existe en Google, se crea uno nuevo
        Entrevista guardada = entrevistaRepository.findById(entrevistaId.longValue()).orElseThrow();
        guardada.setGoogleEventId("evento-perdido");
        mvc.perform(como(evaluador, put("/solicitudes/" + id + "/entrevistas/" + entrevistaId))
                .contentType(MediaType.APPLICATION_JSON).content(entrevista(manana(10)))).andExpect(status().isOk());
        assertThat(guardada.getGoogleEventId()).isNotEqualTo("evento-perdido");

        // Si Google falla al actualizar, la entrevista se guarda igual
        guardada.setGoogleEventId("evento-caido");
        mvc.perform(como(evaluador, put("/solicitudes/" + id + "/entrevistas/" + entrevistaId))
                .contentType(MediaType.APPLICATION_JSON).content(entrevista(manana(11)))).andExpect(status().isOk());

        // Reintento automatico al abrir el calendario cuando Google no creo el evento
        guardada.setGoogleEventId(null);
        FALLAR_EVENTOS.set(true);
        mvc.perform(como(evaluador, post("/google/calendar/sincronizacion")))
                .andExpect(jsonPath("$.copiadas").value(0))
                .andExpect(jsonPath("$.pendientes").value(1));
        FALLAR_EVENTOS.set(false);
        mvc.perform(como(evaluador, post("/google/calendar/sincronizacion")))
                .andExpect(jsonPath("$.copiadas").value(1))
                .andExpect(jsonPath("$.pendientes").value(0));
        assertThat(guardada.getGoogleEventId()).isNotNull();
        mvc.perform(como(analista(), post("/google/calendar/sincronizacion"))).andExpect(status().isForbidden());

        // Al pausar se borra el evento; un evento que ya no existe en Google tampoco es un error
        mvc.perform(como(evaluador, patch("/solicitudes/" + id + "/estado")).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("estado", "EN_PAUSA", "motivo", "Licencia")))).andExpect(status().isOk());
        assertThat(RECIBIDAS).anyMatch(r -> r.startsWith("DELETE /api/calendars/primary/events/"));

        Long otra = crearSolicitud(analista(), evaluador);
        Number otraEntrevista = leer(mvc.perform(como(evaluador, post("/solicitudes/" + otra + "/entrevistas"))
                .contentType(MediaType.APPLICATION_JSON).content(entrevista(manana(14)))).andReturn(), "$.entrevistas[0].id");
        entrevistaRepository.findById(otraEntrevista.longValue()).orElseThrow().setGoogleEventId("evento-perdido");
        mvc.perform(como(evaluador, patch("/solicitudes/" + otra + "/estado")).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("estado", "CANCELADO", "motivo", "Desiste")))).andExpect(status().isOk());
        Long tercera = crearSolicitud(analista(), evaluador);
        Number terceraEntrevista = leer(mvc.perform(como(evaluador, post("/solicitudes/" + tercera + "/entrevistas"))
                .contentType(MediaType.APPLICATION_JSON).content(entrevista(manana(17)))).andReturn(), "$.entrevistas[0].id");
        entrevistaRepository.findById(terceraEntrevista.longValue()).orElseThrow().setGoogleEventId("evento-caido");
        mvc.perform(como(evaluador, patch("/solicitudes/" + tercera + "/estado")).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("estado", "CANCELADO", "motivo", "Desiste")))).andExpect(status().isOk());
    }

    /** Agenda una entrevista en una solicitud nueva del evaluador y devuelve la entrevista guardada. */
    private Entrevista agendarNueva(Usuario evaluador, Instant inicio) throws Exception {
        Long solicitud = crearSolicitud(analista(), evaluador);
        Number id = leer(mvc.perform(como(evaluador, post("/solicitudes/" + solicitud + "/entrevistas"))
                .contentType(MediaType.APPLICATION_JSON).content(entrevista(inicio)))
                .andExpect(status().isCreated()).andReturn(), "$.entrevistas[0].id");
        return entrevistaRepository.findById(id.longValue()).orElseThrow();
    }

    private static String movido(Instant inicio, Instant fin) {
        return "{\"status\":\"confirmed\",\"start\":{\"dateTime\":\"" + inicio + "\"},\"end\":{\"dateTime\":\"" + fin + "\"}}";
    }

    @Test
    void creaLaEntrevistaOnlineConMeetEInvitaSoloACorreosReales() throws Exception {
        Usuario evaluador = evaluadorConectado();
        Long id = crearSolicitud(analista(), evaluador);
        solicitudRepository.findById(id).orElseThrow().getCandidato().setCorreo("felipe.demo@gmail.com");

        String online = "{\"inicio\":\"" + manana(9) + "\",\"duracionMinutos\":60,\"modalidad\":\"ONLINE\","
                + "\"invitados\":[\"Otro.Evaluador@gmail.com\",\"jefa@aquachile.cl\",\"evaluador@gmail.test\",\"otro.evaluador@gmail.com\"]}";
        Number entrevistaId = leer(mvc.perform(como(evaluador, post("/solicitudes/" + id + "/entrevistas"))
                        .contentType(MediaType.APPLICATION_JSON).content(online))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.entrevistas[0].meetUrl").value(org.hamcrest.Matchers.startsWith("https://meet.google.com/aqu-")))
                .andExpect(jsonPath("$.entrevistas[0].googleEventId").value(org.hamcrest.Matchers.startsWith("evento-")))
                .andExpect(jsonPath("$.entrevistas[0].invitados.length()").value(3))
                .andReturn(), "$.entrevistas[0].id");

        String creacion = CUERPOS.get(0);
        assertThat(creacion).startsWith("POST conferenceDataVersion=1&sendUpdates=all")
                .contains("hangoutsMeet", "felipe.demo@gmail.com", "otro.evaluador@gmail.com")
                .doesNotContain("jefa@aquachile.cl", "\"email\":\"evaluador@gmail.test\"");

        // Al pasar a presencial se quita el Meet del evento y de la reserva
        mvc.perform(como(evaluador, put("/solicitudes/" + id + "/entrevistas/" + entrevistaId))
                        .contentType(MediaType.APPLICATION_JSON).content(entrevista(manana(10))))
                .andExpect(jsonPath("$.entrevistas[0].meetUrl").doesNotExist());
        assertThat(CUERPOS.get(1)).startsWith("PATCH conferenceDataVersion=1&sendUpdates=all").contains("\"conferenceData\":null");

        // De vuelta a online pide un Meet nuevo
        mvc.perform(como(evaluador, put("/solicitudes/" + id + "/entrevistas/" + entrevistaId))
                        .contentType(MediaType.APPLICATION_JSON).content(online.replace(manana(9).toString(), manana(11).toString())))
                .andExpect(jsonPath("$.entrevistas[0].meetUrl").value("https://meet.google.com/aqu-patch"));
        assertThat(CUERPOS.get(2)).contains("createRequest");

        // Invitados invalidos se rechazan con un mensaje claro
        mvc.perform(como(evaluador, put("/solicitudes/" + id + "/entrevistas/" + entrevistaId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inicio\":\"" + manana(12) + "\",\"duracionMinutos\":60,\"modalidad\":\"ONLINE\",\"invitados\":[\"no-es-correo\"]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void aplicaEnAquaChileLoQueSeBorroOMovioDesdeGoogle() throws Exception {
        Usuario evaluador = evaluadorConectado();
        Entrevista borrada = agendarNueva(evaluador, manana(8));
        Entrevista cancelada = agendarNueva(evaluador, manana(9));
        Entrevista movida = agendarNueva(evaluador, manana(10));
        Entrevista alPasado = agendarNueva(evaluador, manana(11));
        Entrevista cruzada = agendarNueva(evaluador, manana(12));
        Entrevista diaCompleto = agendarNueva(evaluador, manana(13));
        Entrevista conError = agendarNueva(evaluador, manana(14));
        Instant inicioCruzada = cruzada.getInicio();

        LECTURAS.put(borrada.getGoogleEventId(), "404");
        LECTURAS.put(cancelada.getGoogleEventId(), "{\"status\":\"cancelled\"}");
        LECTURAS.put(movida.getGoogleEventId(), movido(manana(16), manana(17)));
        LECTURAS.put(alPasado.getGoogleEventId(), movido(Instant.now().minus(2, ChronoUnit.HOURS), Instant.now().minus(1, ChronoUnit.HOURS)));
        LECTURAS.put(cruzada.getGoogleEventId(), movido(manana(16), manana(17)));
        LECTURAS.put(diaCompleto.getGoogleEventId(), "{\"status\":\"confirmed\",\"start\":{\"date\":\"2026-12-25\"},\"end\":{\"date\":\"2026-12-26\"}}");
        LECTURAS.put(conError.getGoogleEventId(), "500");

        mvc.perform(como(evaluador, post("/google/calendar/sincronizacion")))
                .andExpect(jsonPath("$.canceladas").value(2))
                .andExpect(jsonPath("$.reprogramadas").value(1));

        assertThat(borrada.getEstado()).isEqualTo(EstadoEntrevista.CANCELADA);
        assertThat(borrada.getGoogleEventId()).isNull();
        assertThat(cancelada.getEstado()).isEqualTo(EstadoEntrevista.CANCELADA);
        assertThat(movida.getInicio()).isEqualTo(manana(16));
        assertThat(movida.getFin()).isEqualTo(manana(17));
        // Hora no valida o cruzada: se mantiene la de AquaChile y se corrige el evento en Google
        assertThat(alPasado.getInicio()).isEqualTo(manana(11));
        assertThat(cruzada.getInicio()).isEqualTo(inicioCruzada);
        assertThat(RECIBIDAS).contains("PATCH /api/calendars/primary/events/" + cruzada.getGoogleEventId());
        // Sin datos claros no se toca nada
        assertThat(diaCompleto.getEstado()).isEqualTo(EstadoEntrevista.AGENDADA);
        assertThat(conError.getEstado()).isEqualTo(EstadoEntrevista.AGENDADA);

        // La solicitud con la entrevista cancelada queda en el historial y se puede volver a agendar
        Long solicitud = borrada.getSolicitud().getId();
        mvc.perform(como(evaluador, get("/solicitudes/" + solicitud)))
                .andExpect(jsonPath("$.historial[*].comentario", org.hamcrest.Matchers.hasItem(containsString("se eliminó el evento desde Google Calendar"))));
        mvc.perform(como(evaluador, post("/solicitudes/" + solicitud + "/entrevistas"))
                .contentType(MediaType.APPLICATION_JSON).content(entrevista(manana(20)))).andExpect(status().isCreated());
    }

    @Test
    void muestraLosFeriadosDeGoogle() throws Exception {
        String desde = "2026-12-01T00:00:00Z";
        String hasta = "2027-01-01T00:00:00Z";
        Usuario sinConectar = evaluador();
        mvc.perform(como(sinConectar, get("/google/calendar/feriados").param("desde", desde).param("hasta", hasta)))
                .andExpect(jsonPath("$.length()").value(0));

        Usuario evaluador = evaluadorConectado();
        mvc.perform(como(evaluador, get("/google/calendar/feriados").param("desde", desde).param("hasta", hasta)))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].fecha").value("2026-12-25"))
                .andExpect(jsonPath("$[0].nombre").value("Navidad"));
        FALLAR_EVENTOS.set(true);
        mvc.perform(como(evaluador, get("/google/calendar/feriados").param("desde", desde).param("hasta", hasta)))
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(como(evaluador, get("/google/calendar/feriados").param("desde", hasta).param("hasta", desde)))
                .andExpect(status().isBadRequest());
        mvc.perform(como(analista(), get("/google/calendar/feriados").param("desde", desde).param("hasta", hasta)))
                .andExpect(status().isForbidden());
    }

    @Test
    void renuevaElPermisoGuardadoYOlvidaLaConexionSiGoogleLaRevoco() throws Exception {
        // Conexiones guardadas en la base (como si el backend se hubiera reiniciado): hay que renovar el token
        Usuario conPermiso = evaluador();
        guardarConexion(conPermiso, "vigente");
        Long id = crearSolicitud(analista(), conPermiso);
        mvc.perform(como(conPermiso, post("/solicitudes/" + id + "/entrevistas"))
                        .contentType(MediaType.APPLICATION_JSON).content(entrevista(manana(9))))
                .andExpect(jsonPath("$.entrevistas[0].enGoogleCalendar").value(true));

        Usuario revocado = evaluador();
        guardarConexion(revocado, "revocado");
        Long otra = crearSolicitud(analista(), revocado);
        mvc.perform(como(revocado, post("/solicitudes/" + otra + "/entrevistas"))
                        .contentType(MediaType.APPLICATION_JSON).content(entrevista(manana(12))))
                .andExpect(jsonPath("$.entrevistas[0].enGoogleCalendar").value(false));
        assertThat(conexionRepository.findByUsuarioId(revocado.getId())).isEmpty();

        Usuario caido = evaluador();
        guardarConexion(caido, "falla");
        Long tercera = crearSolicitud(analista(), caido);
        mvc.perform(como(caido, post("/solicitudes/" + tercera + "/entrevistas"))
                        .contentType(MediaType.APPLICATION_JSON).content(entrevista(manana(15))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.entrevistas[0].enGoogleCalendar").value(false));
        assertThat(conexionRepository.findByUsuarioId(caido.getId())).isPresent();

    }

    private void guardarConexion(Usuario usuario, String refreshToken) {
        GoogleConexion conexion = new GoogleConexion();
        conexion.setUsuario(usuario);
        conexion.setGoogleEmail(null);
        conexion.setRefreshTokenCifrado(cifrador.cifrar(refreshToken));
        conexion.setConectadoEn(Instant.now());
        conexionRepository.save(conexion);
    }
}
