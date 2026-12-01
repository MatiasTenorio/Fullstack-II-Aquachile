package com.duoc.aquachile_backend.correo;

import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Envio real por la API HTTP de Brevo (app.mail.enabled=true y app.mail.proveedor=brevo).
 * Se usa en el despliegue en Render: su plan gratuito bloquea los puertos SMTP (25, 465 y 587),
 * pero permite llamadas HTTPS. El remitente (app.mail.from) debe estar verificado en Brevo.
 */
@Component
@ConditionalOnExpression("${app.mail.enabled:false} and '${app.mail.proveedor:smtp}' == 'brevo'")
public class CorreoBrevo implements EnviadorCorreo {

    private final RestClient http = RestClient.create();
    private final String apiKey;
    private final String url;
    private final String remitente;
    private final String nombreRemitente;

    public CorreoBrevo(@Value("${app.mail.brevo.api-key:}") String apiKey,
                       @Value("${app.mail.brevo.url:https://api.brevo.com/v3/smtp/email}") String url,
                       @Value("${app.mail.from:}") String remitente,
                       @Value("${app.mail.nombre-remitente:AquaChile}") String nombreRemitente) {
        if (apiKey == null || apiKey.isBlank() || remitente == null || remitente.isBlank()) {
            throw new IllegalStateException(
                    "app.mail.proveedor=brevo pero falta la configuracion: define BREVO_API_KEY y MAIL_FROM");
        }
        this.apiKey = apiKey;
        this.url = url;
        this.remitente = remitente;
        this.nombreRemitente = nombreRemitente;
    }

    @Override
    public void enviar(String destinatario, String asunto, String texto) {
        Map<String, Object> correo = Map.of(
                "sender", Map.of("name", nombreRemitente, "email", remitente),
                "to", List.of(Map.of("email", destinatario)),
                "subject", asunto,
                "textContent", texto);
        // Si Brevo responde con error (clave invalida, remitente no verificado, limite diario), se lanza
        // una excepcion y quien envia decide que hacer (los avisos solo quedan en el log).
        http.post()
                .uri(url)
                .header("api-key", apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .body(correo)
                .retrieve()
                .toBodilessEntity();
    }
}
