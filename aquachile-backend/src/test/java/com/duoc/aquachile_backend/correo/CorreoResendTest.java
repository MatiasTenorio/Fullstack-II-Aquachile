package com.duoc.aquachile_backend.correo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClientResponseException;

/** Llamada a la API de Resend contra un servidor HTTP local que la imita. */
class CorreoResendTest {

    private final AtomicReference<String> cuerpo = new AtomicReference<>();
    private final AtomicReference<String> autorizacion = new AtomicReference<>();

    private HttpServer servidor(int estado) throws IOException {
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/emails", intercambio -> {
            autorizacion.set(intercambio.getRequestHeaders().getFirst("Authorization"));
            cuerpo.set(new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] respuesta = (estado == 200 ? "{\"id\":\"abc-123\"}" : "{\"message\":\"API key is invalid\"}")
                    .getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().add("Content-Type", "application/json");
            intercambio.sendResponseHeaders(estado, respuesta.length);
            intercambio.getResponseBody().write(respuesta);
            intercambio.close();
        });
        servidor.start();
        return servidor;
    }

    private static String url(HttpServer servidor) {
        return "http://127.0.0.1:" + servidor.getAddress().getPort() + "/emails";
    }

    @Test
    void enviaElCorreoConLaClaveYElRemitente() throws IOException {
        HttpServer servidor = servidor(200);
        try {
            new CorreoResend("re_prueba", url(servidor), "onboarding@resend.dev", "AquaChile")
                    .enviar("mat.tenorio@duocuc.cl", "Asunto de prueba", "Hola\n\nMundo");

            assertThat(autorizacion.get()).isEqualTo("Bearer re_prueba");
            assertThat(cuerpo.get()).contains("\"from\":\"AquaChile <onboarding@resend.dev>\"",
                    "\"to\":[\"mat.tenorio@duocuc.cl\"]", "\"subject\":\"Asunto de prueba\"", "\"text\":\"Hola\\n\\nMundo\"",
                    "\"html\":");
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void unErrorDeResendLanzaExcepcion() throws IOException {
        HttpServer servidor = servidor(401);
        try {
            CorreoResend resend = new CorreoResend("re_mala", url(servidor), "onboarding@resend.dev", "AquaChile");
            assertThatThrownBy(() -> resend.enviar("a@b.cl", "x", "y")).isInstanceOf(RestClientResponseException.class);
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void exigeClaveYRemitente() {
        assertThatThrownBy(() -> new CorreoResend(" ", "http://x", "a@b.cl", "AquaChile"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("RESEND_KEY");
        assertThatThrownBy(() -> new CorreoResend("re_x", "http://x", "", "AquaChile"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new CorreoResend(null, "http://x", null, "AquaChile"))
                .isInstanceOf(IllegalStateException.class);
    }
}
