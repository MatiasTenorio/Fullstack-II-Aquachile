package com.duoc.aquachile_backend.correo;

import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Envio real por la API HTTP de Resend (app.mail.enabled=true y app.mail.proveedor=resend).
 * Funciona en Render, que bloquea SMTP en su plan gratuito pero permite HTTPS. Envia el correo en
 * texto y en HTML (plantilla de PlantillaCorreo). Sin dominio verificado, Resend solo entrega al correo
 * de la cuenta: por eso en la demostracion se usa app.mail.redirigir-a (ver ServicioCorreo).
 */
@Component
@ConditionalOnExpression("${app.mail.enabled:false} and '${app.mail.proveedor:smtp}' == 'resend'")
public class CorreoResend implements EnviadorCorreo {

    private final RestClient http = RestClient.create();
    private final String apiKey;
    private final String url;
    private final String remitente;
    private final String nombreRemitente;

    public CorreoResend(@Value("${app.mail.resend.api-key:}") String apiKey,
                        @Value("${app.mail.resend.url:https://api.resend.com/emails}") String url,
                        @Value("${app.mail.from:}") String remitente,
                        @Value("${app.mail.nombre-remitente:AquaChile}") String nombreRemitente) {
        if (apiKey == null || apiKey.isBlank() || remitente == null || remitente.isBlank()) {
            throw new IllegalStateException(
                    "app.mail.proveedor=resend pero falta la configuracion: define RESEND_KEY y MAIL_FROM");
        }
        this.apiKey = apiKey;
        this.url = url;
        this.remitente = remitente;
        this.nombreRemitente = nombreRemitente;
    }

    @Override
    public void enviar(String destinatario, String asunto, String texto) {
        Map<String, Object> correo = Map.of(
                "from", nombreRemitente + " <" + remitente + ">",
                "to", List.of(destinatario),
                "subject", asunto,
                "text", texto,
                "html", PlantillaCorreo.html(asunto, texto));
        // Si Resend responde con error (clave invalida, destinatario no permitido, limite) se lanza una
        // excepcion; ServicioCorreo la registra y decide si avisar al usuario.
        http.post()
                .uri(url)
                .headers(h -> h.setBearerAuth(apiKey))
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .body(correo)
                .retrieve()
                .toBodilessEntity();
    }
}
