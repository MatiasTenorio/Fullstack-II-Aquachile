package com.duoc.aquachile_backend.ia;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Configuracion del asistente de IA (Groq). Queda activa al configurar la clave (app.ia.api-key en
 * application-local.properties o la variable GROQ_API_KEY); sin clave el sistema funciona igual y las
 * pantallas indican que la IA no esta disponible. Con app.ia.enabled=false se apaga aunque haya clave.
 */
@Slf4j
@Getter
@Component
public class IaConfig {

    private final boolean enabled;
    private final String apiKey;
    private final String modelo;
    private final String url;
    private final int timeoutSegundos;
    private final int maxCaracteresCv;

    public IaConfig(@Value("${app.ia.enabled:true}") boolean enabled,
                    @Value("${app.ia.api-key:}") String apiKey,
                    @Value("${app.ia.modelo:openai/gpt-oss-120b}") String modelo,
                    @Value("${app.ia.url:https://api.groq.com/openai/v1/chat/completions}") String url,
                    @Value("${app.ia.timeout-segundos:40}") int timeoutSegundos,
                    @Value("${app.ia.max-caracteres-cv:12000}") int maxCaracteresCv) {
        this.enabled = enabled;
        this.apiKey = apiKey;
        this.modelo = modelo;
        this.url = url;
        this.timeoutSegundos = timeoutSegundos;
        this.maxCaracteresCv = maxCaracteresCv;
        if (disponible()) {
            log.info("Asistente de IA activado (Groq, modelo {})", modelo);
        } else if (!enabled) {
            log.info("Asistente de IA desactivado (app.ia.enabled=false)");
        } else {
            log.warn("Asistente de IA desactivado: falta la clave. Agrega app.ia.api-key en application-local.properties");
        }
    }

    /** La IA se puede usar solo si esta activada y tiene clave. */
    public boolean disponible() {
        return enabled && apiKey != null && !apiKey.isBlank();
    }
}
