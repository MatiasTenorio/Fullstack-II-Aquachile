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
        return new ClienteGroq(new IaConfig(true, "clave-secreta", "llama-prueba", url, 5, 12000));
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
            ClienteGroq cliente = new ClienteGroq(new IaConfig(true, "clave", "llama-prueba", url, 5, 12000));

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
        ClienteGroq cliente = new ClienteGroq(new IaConfig(true, "clave", "m", "http://127.0.0.1:1/chat", 2, 12000));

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
        assertThatThrownBy(() -> new ClienteGroq(apagada).completar(List.of(MensajeIa.usuario("Hola")), false))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }
}
