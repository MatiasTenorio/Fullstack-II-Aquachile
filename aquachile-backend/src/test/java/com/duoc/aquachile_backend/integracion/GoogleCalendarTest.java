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
    private static final HttpServer GOOGLE = iniciarGoogle();

    @Autowired
    private GoogleConexionRepository conexionRepository;

    @Autowired
    private EntrevistaRepository entrevistaRepository;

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
                responder(intercambio, 200, "{\"id\":\"evento-" + EVENTOS.incrementAndGet() + "\"}");
            }
        } else if (ruta.startsWith("/api/calendars/primary/events/")) {
            boolean perdido = ruta.endsWith("/evento-perdido");
            boolean caido = ruta.endsWith("/evento-caido");
            responder(intercambio, perdido ? 410 : caido ? 500 : 200, "{}");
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
                .andExpect(header().string("Location", endsWith("/calendario?google=" + resultado)));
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

        mvc.perform(como(evaluador, delete("/google/calendar/conexion")))
                .andExpect(jsonPath("$.conectado").value(false));
        assertThat(RECIBIDAS).contains("POST /revoke");
        assertThat(conexionRepository.findByUsuarioId(evaluador.getId())).isEmpty();
        // Desconectar sin conexion no falla
        mvc.perform(como(evaluador, delete("/google/calendar/conexion"))).andExpect(status().isOk());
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
        assertThat(RECIBIDAS).anyMatch(r -> r.startsWith("PUT /api/calendars/primary/events/evento-"));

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

        // Revocar en Google puede fallar: la conexion se quita igual
        conexionRepository.findByUsuarioId(caido.getId()).orElseThrow().setRefreshTokenCifrado("no-es-base64-valido");
        mvc.perform(como(caido, delete("/google/calendar/conexion"))).andExpect(jsonPath("$.conectado").value(false));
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
