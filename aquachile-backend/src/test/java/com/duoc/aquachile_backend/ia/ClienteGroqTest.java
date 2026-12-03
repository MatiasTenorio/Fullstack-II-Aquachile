package com.duoc.aquachile_backend.ia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Cliente de Groq contra un servidor HTTP local que imita la API. */
class ClienteGroqTest {

    private final UsoIa uso = new UsoIa(200000);

    private static final String RESPUESTA = "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"Hola\"}}]}";

    /** Levanta un servidor que responde siempre con el estado y cuerpo indicados y guarda lo recibido. */
    private HttpServer servidor(int estado, String cuerpo, AtomicReference<String> recibido, AtomicReference<String> clave) throws IOException {
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/chat", intercambio -> {
            recibido.set(new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            clave.set(intercambio.getRequestHeaders().getFirst("Authorization"));
            byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().add("Content-Type", "application/json");
            intercambio.sendResponseHeaders(estado, bytes.length);
            intercambio.getResponseBody().write(bytes);
            intercambio.close();
        });
        servidor.start();
        return servidor;
    }

    private ClienteGroq cliente(HttpServer servidor) {
        String url = "http://127.0.0.1:" + servidor.getAddress().getPort() + "/chat";
        return new ClienteGroq(new IaConfig(true, "clave-secreta", "llama-prueba", url, 5, 12000), uso);
    }

    @Test
    void enviaElModeloLaClaveYLosMensajes() throws IOException {
        AtomicReference<String> recibido = new AtomicReference<>();
        AtomicReference<String> clave = new AtomicReference<>();
        HttpServer servidor = servidor(200, RESPUESTA, recibido, clave);
        try {
            String texto = cliente(servidor).completar(List.of(MensajeIa.sistema("Reglas"), MensajeIa.usuario("Hola?")), true);

            assertThat(texto).isEqualTo("Hola");
            assertThat(clave.get()).isEqualTo("Bearer clave-secreta");
            assertThat(recibido.get()).contains("\"model\":\"llama-prueba\"", "\"role\":\"system\"", "\"content\":\"Hola?\"",
                    "\"response_format\":{\"type\":\"json_object\"}");
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void sinJsonNoPideFormato() throws IOException {
        AtomicReference<String> recibido = new AtomicReference<>();
        HttpServer servidor = servidor(200, RESPUESTA, recibido, new AtomicReference<>());
        try {
            cliente(servidor).completar(List.of(MensajeIa.usuario("Hola"), MensajeIa.asistente("Hola")), false);
            assertThat(recibido.get()).doesNotContain("response_format");
            assertThat(cliente(servidor).modelo()).isEqualTo("llama-prueba");
        } finally {
            servidor.stop(0);
        }
    }

    private void esperarError(int estadoGroq, HttpStatus esperado, String mensaje) throws IOException {
        HttpServer servidor = servidor(estadoGroq, "{\"error\":{}}", new AtomicReference<>(), new AtomicReference<>());
        try {
            assertThatThrownBy(() -> cliente(servidor).completar(List.of(MensajeIa.usuario("Hola")), false))
                    .isInstanceOfSatisfying(ResponseStatusException.class, e -> {
                        assertThat(e.getStatusCode()).isEqualTo(esperado);
                        assertThat(e.getReason()).contains(mensaje);
                    });
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void traduceLosErroresDeGroq() throws IOException {
        esperarError(401, HttpStatus.BAD_GATEWAY, "app.ia.api-key");
        esperarError(403, HttpStatus.BAD_GATEWAY, "permisos");
        esperarError(404, HttpStatus.BAD_GATEWAY, "llama-prueba");
        esperarError(413, HttpStatus.BAD_GATEWAY, "demasiado largo");
        esperarError(429, HttpStatus.TOO_MANY_REQUESTS, "límite");
        esperarError(500, HttpStatus.BAD_GATEWAY, "código 500");
    }

    @Test
    void un404MuestraElMensajeDeGroqYLosModelosDisponibles() throws IOException {
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/openai/v1/chat/completions", intercambio -> responder(intercambio, 404,
                "{\"error\":{\"message\":\"The model `llama-prueba` does not exist or you do not have access to it.\","
                        + "\"type\":\"invalid_request_error\",\"code\":\"model_not_found\"}}"));
        servidor.createContext("/openai/v1/models", intercambio -> responder(intercambio, 200,
                "{\"data\":[{\"id\":\"openai/gpt-oss-120b\"},{\"id\":\"whisper-large-v3\"},{\"id\":\"llama-3.1-8b-instant\"}]}"));
        servidor.start();
        try {
            String url = "http://127.0.0.1:" + servidor.getAddress().getPort() + "/openai/v1/chat/completions";
            ClienteGroq cliente = new ClienteGroq(new IaConfig(true, "clave", "llama-prueba", url, 5, 12000), uso);

            assertThat(cliente.modelosDisponibles()).containsExactly("llama-3.1-8b-instant", "openai/gpt-oss-120b");
            assertThatThrownBy(() -> cliente.completar(List.of(MensajeIa.usuario("Hola")), false))
                    .isInstanceOfSatisfying(ResponseStatusException.class, e -> assertThat(e.getReason())
                            .contains("Groq no permite usar el modelo llama-prueba",
                                    "does not exist or you do not have access to it. (model_not_found)",
                                    "Modelos disponibles con tu clave: llama-3.1-8b-instant, openai/gpt-oss-120b")
                            .doesNotContain("whisper"));
        } finally {
            servidor.stop(0);
        }
    }

    private static void responder(com.sun.net.httpserver.HttpExchange intercambio, int estado, String cuerpo) throws IOException {
        intercambio.getRequestBody().readAllBytes();
        byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().add("Content-Type", "application/json");
        intercambio.sendResponseHeaders(estado, bytes.length);
        intercambio.getResponseBody().write(bytes);
        intercambio.close();
    }

    /** Servidor que responde siempre igual, con las cabeceras indicadas, y cuenta las peticiones. */
    private HttpServer servidorCon(int estado, String cuerpo, java.util.Map<String, String> cabeceras,
                                   java.util.concurrent.atomic.AtomicInteger peticiones) throws IOException {
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/chat", intercambio -> {
            peticiones.incrementAndGet();
            intercambio.getRequestBody().readAllBytes();
            cabeceras.forEach((nombre, valor) -> intercambio.getResponseHeaders().add(nombre, valor));
            intercambio.getResponseHeaders().add("Content-Type", "application/json");
            byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
            intercambio.sendResponseHeaders(estado, bytes.length);
            intercambio.getResponseBody().write(bytes);
            intercambio.close();
        });
        servidor.start();
        return servidor;
    }

    @Test
    void registraLosTokensYLasConsultasDiariasQueInformaGroq() throws IOException {
        String cuerpo = "{\"choices\":[{\"message\":{\"content\":\"Hola\"}}],\"usage\":{\"total_tokens\":1500}}";
        HttpServer servidor = servidorCon(200, cuerpo,
                java.util.Map.of("x-ratelimit-limit-requests", "1000", "x-ratelimit-remaining-requests", "150"),
                new java.util.concurrent.atomic.AtomicInteger());
        try {
            cliente(servidor).completar(List.of(MensajeIa.usuario("Hola")), false);

            UsoIaResponse resumen = uso.resumen();
            assertThat(resumen.tokensUsados()).isEqualTo(1500);
            assertThat(resumen.consultasRestantes()).isEqualTo(150);
            assertThat(resumen.nivel()).isEqualTo("ALTO");
            assertThat(resumen.porcentaje()).isEqualTo(85);
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void cabecerasInvalidasNoRompenLaRespuesta() throws IOException {
        HttpServer servidor = servidorCon(200, RESPUESTA,
                java.util.Map.of("x-ratelimit-limit-requests", "mil", "x-ratelimit-remaining-requests", "5"),
                new java.util.concurrent.atomic.AtomicInteger());
        try {
            assertThat(cliente(servidor).completar(List.of(MensajeIa.usuario("Hola")), false)).isEqualTo("Hola");
            assertThat(uso.resumen().consultasRestantes()).isNull();
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void alAgotarElLimiteDiarioAvisaCuandoVuelveYNoInsisteConGroq() throws IOException {
        java.util.concurrent.atomic.AtomicInteger peticiones = new java.util.concurrent.atomic.AtomicInteger();
        String cuerpo = "{\"error\":{\"message\":\"Rate limit reached for model `openai/gpt-oss-120b` on tokens per day "
                + "(TPD): Limit 200000, Used 199000, Requested 3000. Please try again in 7m26.4s.\",\"code\":\"rate_limit_exceeded\"}}";
        HttpServer servidor = servidorCon(429, cuerpo, java.util.Map.of(), peticiones);
        try {
            ClienteGroq cliente = cliente(servidor);
            assertThatThrownBy(() -> cliente.completar(List.of(MensajeIa.usuario("Hola")), false))
                    .isInstanceOfSatisfying(ResponseStatusException.class, e -> {
                        assertThat(e.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                        assertThat(e.getReason()).contains("límite diario", "8 min");
                    });
            assertThat(uso.resumen().nivel()).isEqualTo("AGOTADO");

            // Mientras siga agotado no se vuelve a llamar a Groq
            assertThatThrownBy(() -> cliente.completar(List.of(MensajeIa.usuario("Hola")), false))
                    .isInstanceOf(ResponseStatusException.class);
            assertThat(peticiones.get()).isEqualTo(1);
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void usaLaCabeceraRetryAfterSiGroqLaEnvia() throws IOException {
        String cuerpo = "{\"error\":{\"message\":\"Rate limit reached on requests per day (RPD)\"}}";
        HttpServer servidor = servidorCon(429, cuerpo, java.util.Map.of("retry-after", "7200"),
                new java.util.concurrent.atomic.AtomicInteger());
        try {
            assertThatThrownBy(() -> cliente(servidor).completar(List.of(MensajeIa.usuario("Hola")), false))
                    .isInstanceOfSatisfying(ResponseStatusException.class, e -> assertThat(e.getReason()).contains("2 h"));
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void calculaLaEsperaDesdeElMensajeDeGroq() {
        assertThat(ClienteGroq.esperaDeGroq(null, "Please try again in 1h2m3s.")).isEqualTo(java.time.Duration.ofSeconds(3723));
        assertThat(ClienteGroq.esperaDeGroq(null, "Please try again in 0.5s")).isEqualTo(java.time.Duration.ofSeconds(1));
        assertThat(ClienteGroq.esperaDeGroq(null, "sin indicacion")).isEqualTo(java.time.Duration.ofHours(1));
        org.springframework.http.HttpHeaders malas = new org.springframework.http.HttpHeaders();
        malas.add("retry-after", "pronto");
        assertThat(ClienteGroq.esperaDeGroq(malas, "try again in 2m")).isEqualTo(java.time.Duration.ofMinutes(2));
        assertThat(ClienteGroq.esLimiteDiario("Rate limit on tokens per minute (TPM)")).isFalse();
    }

    @Test
    void respuestaSinOpcionesEsUnErrorDeLectura() throws IOException {
        HttpServer servidor = servidor(200, "{\"choices\":[]}", new AtomicReference<>(), new AtomicReference<>());
        try {
            assertThatThrownBy(() -> cliente(servidor).completar(List.of(MensajeIa.usuario("Hola")), false))
                    .isInstanceOfSatisfying(ResponseStatusException.class,
                            e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY));
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void servidorInalcanzableEsTiempoAgotado() {
        ClienteGroq cliente = new ClienteGroq(new IaConfig(true, "clave", "m", "http://127.0.0.1:1/chat", 2, 12000), uso);

        assertThatThrownBy(() -> cliente.completar(List.of(MensajeIa.usuario("Hola")), false))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.GATEWAY_TIMEOUT));
    }

    @Test
    void sinConfiguracionNoLlamaAGroq() {
        IaConfig sinClave = new IaConfig(true, " ", "m", "http://127.0.0.1:1/chat", 2, 12000);
        IaConfig apagada = new IaConfig(false, "clave", "m", "http://127.0.0.1:1/chat", 2, 12000);

        assertThat(sinClave.disponible()).isFalse();
        assertThat(apagada.disponible()).isFalse();
        assertThatThrownBy(() -> new ClienteGroq(apagada, uso).completar(List.of(MensajeIa.usuario("Hola")), false))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }
}
