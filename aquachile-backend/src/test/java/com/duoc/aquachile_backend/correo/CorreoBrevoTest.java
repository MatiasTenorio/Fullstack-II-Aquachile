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

/** Envio por la API de Brevo contra un servidor local que la imita. */
class CorreoBrevoTest {

    private HttpServer servidor(int estado, AtomicReference<String> cuerpo, AtomicReference<String> clave) throws IOException {
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/v3/smtp/email", intercambio -> {
            cuerpo.set(new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            clave.set(intercambio.getRequestHeaders().getFirst("api-key"));
            byte[] respuesta = "{\"messageId\":\"<1@brevo>\"}".getBytes(StandardCharsets.UTF_8);
            intercambio.sendResponseHeaders(estado, respuesta.length);
            intercambio.getResponseBody().write(respuesta);
            intercambio.close();
        });
        servidor.start();
        return servidor;
    }

    private static String url(HttpServer servidor) {
        return "http://127.0.0.1:" + servidor.getAddress().getPort() + "/v3/smtp/email";
    }

    @Test
    void enviaElCorreoConLaClaveYElRemitenteVerificado() throws IOException {
        AtomicReference<String> cuerpo = new AtomicReference<>();
        AtomicReference<String> clave = new AtomicReference<>();
        HttpServer servidor = servidor(201, cuerpo, clave);
        try {
            new CorreoBrevo("xkeysib-prueba", url(servidor), "aquachile.pruebas@gmail.com", "AquaChile")
                    .enviar("ana@correo.cl", "Código - AquaChile", "Tu código es 123456");

            assertThat(clave.get()).isEqualTo("xkeysib-prueba");
            assertThat(cuerpo.get()).contains("\"email\":\"aquachile.pruebas@gmail.com\"", "\"name\":\"AquaChile\"",
                    "\"to\":[{\"email\":\"ana@correo.cl\"}]", "\"subject\":\"Código - AquaChile\"",
                    "\"textContent\":\"Tu código es 123456\"");
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void unErrorDeBrevoSeInformaComoExcepcion() throws IOException {
        HttpServer servidor = servidor(401, new AtomicReference<>(), new AtomicReference<>());
        try {
            CorreoBrevo brevo = new CorreoBrevo("clave-mala", url(servidor), "aquachile.pruebas@gmail.com", "AquaChile");
            assertThatThrownBy(() -> brevo.enviar("ana@correo.cl", "Asunto", "Texto"))
                    .isInstanceOf(RestClientResponseException.class);
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void exigeClaveYRemitente() {
        assertThatThrownBy(() -> new CorreoBrevo(" ", "http://x", "a@b.cl", "AquaChile"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("BREVO_API_KEY");
        assertThatThrownBy(() -> new CorreoBrevo("clave", "http://x", "", "AquaChile"))
                .isInstanceOf(IllegalStateException.class);
    }
}
