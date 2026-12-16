package com.duoc.aquachile_backend.ia;

import java.net.ProxySelector;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

/**
 * Cliente de la API de Groq (compatible con la de OpenAI: POST /chat/completions).
 * Solo envia lo que recibe: quien lo llama es responsable de quitar los datos personales.
 */
@Slf4j
@Component
public class ClienteGroq implements ClienteIa {

    private final IaConfig config;
    private final UsoIa uso;
    private final RestClient http;

    public ClienteGroq(IaConfig config, UsoIa uso) {
        this.config = config;
        this.uso = uso;
        Duration limite = Duration.ofSeconds(config.getTimeoutSegundos());
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).proxy(ProxySelector.getDefault()).build());
        fabrica.setReadTimeout(limite);
        this.http = RestClient.builder().requestFactory(fabrica).build();
    }

    @Override
    public String modelo() {
        return config.getModelo();
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public String completar(List<MensajeIa> mensajes, boolean json) {
        if (!config.disponible()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "El asistente de IA no está configurado en este servidor");
        }
        // Si ya se agoto el limite diario no tiene sentido llamar a Groq: se avisa cuando vuelve a estar disponible
        Duration espera = uso.esperaPendiente();
        if (espera != null) {
            throw limiteDiario(espera);
        }
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("model", config.getModelo());
        cuerpo.put("messages", mensajes);
        // Temperatura baja: respuestas mas estables y menos "creativas" para un uso de apoyo
        cuerpo.put("temperature", json ? 0.2 : 0.4);
        cuerpo.put("max_tokens", 4000);
        // Los modelos gpt-oss "piensan" antes de responder y ese razonamiento usa parte de max_tokens:
        // con esfuerzo bajo la respuesta llega completa y mas rapido
        if (config.getModelo().startsWith("openai/gpt-oss")) {
            cuerpo.put("reasoning_effort", "low");
        }
        if (json) {
            cuerpo.put("response_format", Map.of("type", "json_object"));
        }
        try {
            ResponseEntity<Map> entidad = http.post()
                    .uri(config.getUrl())
                    .headers(h -> h.setBearerAuth(config.getApiKey()))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(cuerpo)
                    .retrieve()
                    .toEntity(Map.class);
            Map<String, Object> respuesta = entidad.getBody();
            registrarUso(respuesta, entidad.getHeaders());
            List<Map<String, Object>> opciones = (List<Map<String, Object>>) respuesta.get("choices");
            Map<String, Object> mensaje = (Map<String, Object>) opciones.get(0).get("message");
            return String.valueOf(mensaje.get("content"));
        } catch (RestClientResponseException e) {
            log.warn("Groq respondio {}: {}", e.getStatusCode().value(), e.getResponseBodyAsString());
            String mensaje = mensajeDeGroq(e);
            if (e.getStatusCode().value() == 429 && esLimiteDiario(mensaje)) {
                Duration hastaRenovar = esperaDeGroq(e.getResponseHeaders(), mensaje);
                uso.limiteAlcanzado(hastaRenovar);
                throw limiteDiario(hastaRenovar);
            }
            throw traducir(e.getStatusCode().value(), mensaje);
        } catch (ResourceAccessException e) {
            log.warn("No se pudo contactar a Groq: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT,
                    "El servicio de IA no respondió a tiempo. Intenta nuevamente.");
        } catch (RuntimeException e) {
            if (e instanceof ResponseStatusException r) {
                throw r;
            }
            log.warn("Respuesta inesperada de Groq", e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "El servicio de IA envió una respuesta que no se pudo leer");
        }
    }

    /** Suma los tokens de la respuesta y guarda las consultas diarias que informa Groq. */
    @SuppressWarnings("unchecked")
    private void registrarUso(Map<String, Object> respuesta, HttpHeaders cabeceras) {
        long tokens = 0;
        if (respuesta != null && respuesta.get("usage") instanceof Map<?, ?> consumo
                && consumo.get("total_tokens") instanceof Number total) {
            tokens = total.longValue();
        }
        uso.registrar(tokens, entero(cabeceras, "x-ratelimit-limit-requests"),
                entero(cabeceras, "x-ratelimit-remaining-requests"));
    }

    private static Integer entero(HttpHeaders cabeceras, String nombre) {
        try {
            String valor = cabeceras == null ? null : cabeceras.getFirst(nombre);
            return valor == null ? null : Integer.valueOf(valor.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Groq explica en el mensaje que limite se alcanzo, por ejemplo "tokens per day (TPD)" o "requests per day (RPD)". */
    static boolean esLimiteDiario(String mensaje) {
        String texto = mensaje.toLowerCase(java.util.Locale.ROOT);
        return texto.contains("per day") || texto.contains("(tpd)") || texto.contains("(rpd)");
    }

    private static final Pattern REINTENTO = Pattern.compile("try again in ((?:\\d+h)?(?:\\d+m)?(?:[\\d.]+s)?)");
    private static final Pattern PARTE = Pattern.compile("([\\d.]+)([hms])");

    /** Cuanto esperar: la cabecera retry-after (segundos) o el "Please try again in 1h2m3.5s" del mensaje. */
    static Duration esperaDeGroq(HttpHeaders cabeceras, String mensaje) {
        String reintentar = cabeceras == null ? null : cabeceras.getFirst("retry-after");
        if (reintentar != null) {
            try {
                return Duration.ofSeconds(Math.max(1, Long.parseLong(reintentar.trim())));
            } catch (NumberFormatException ignorada) {
                // se intenta con el mensaje
            }
        }
        Matcher m = REINTENTO.matcher(mensaje);
        if (m.find() && !m.group(1).isEmpty()) {
            double segundos = 0;
            Matcher parte = PARTE.matcher(m.group(1));
            while (parte.find()) {
                double valor = Double.parseDouble(parte.group(1));
                segundos += switch (parte.group(2)) {
                    case "h" -> valor * 3600;
                    case "m" -> valor * 60;
                    default -> valor;
                };
            }
            return Duration.ofSeconds(Math.max(1, (long) Math.ceil(segundos)));
        }
        return Duration.ofHours(1);
    }

    private static ResponseStatusException limiteDiario(Duration espera) {
        return new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                "Se alcanzó el límite diario de uso gratuito de la IA (Groq). Vuelve a estar disponible en aprox. "
                        + UsoIa.describir(espera) + ".");
    }

    private static final Pattern MENSAJE = Pattern.compile("\"message\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Pattern CODIGO = Pattern.compile("\"code\"\\s*:\\s*\"([^\"]*)\"");

    /** Texto del error que explica Groq: {"error": {"message": "...", "code": "..."}}. */
    static String mensajeDeGroq(RestClientResponseException e) {
        String cuerpo = e.getResponseBodyAsString();
        Matcher mensaje = MENSAJE.matcher(cuerpo);
        if (!mensaje.find()) {
            return "";
        }
        Matcher codigo = CODIGO.matcher(cuerpo);
        return mensaje.group(1).replace("\\\"", "\"").replace("\\u0060", "`")
                + (codigo.find() ? " (" + codigo.group(1) + ")" : "");
    }

    /**
     * Modelos que la clave puede usar (GET /models). Sirve para explicar un 404: el modelo puede no existir,
     * haber sido retirado o estar bloqueado para el proyecto de Groq.
     */
    @SuppressWarnings("unchecked")
    List<String> modelosDisponibles() {
        String url = config.getUrl().replaceFirst("/chat/completions$", "/models");
        try {
            Map<String, Object> respuesta = http.get().uri(url)
                    .headers(h -> h.setBearerAuth(config.getApiKey()))
                    .retrieve().body(Map.class);
            return ((List<Map<String, Object>>) respuesta.get("data")).stream()
                    .map(m -> String.valueOf(m.get("id")))
                    .filter(id -> !id.contains("whisper") && !id.contains("guard") && !id.contains("orpheus") && !id.contains("tts"))
                    .sorted()
                    .toList();
        } catch (RuntimeException ignorada) {
            return List.of();
        }
    }

    private ResponseStatusException traducir(int estado, String mensajeGroq) {
        String detalle = mensajeGroq.isBlank() ? "" : " Groq dice: " + mensajeGroq + ".";
        if (estado == 404) {
            List<String> modelos = modelosDisponibles();
            String disponibles = modelos.isEmpty() ? ""
                    : " Modelos disponibles con tu clave: " + String.join(", ", modelos.stream().limit(8).toList())
                    + ". Configura uno con app.ia.modelo en application-local.properties.";
            return new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Groq no permite usar el modelo " + config.getModelo() + " con esta clave." + detalle + disponibles);
        }
        return switch (estado) {
            case 401 -> new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "La clave de Groq no es válida. Revisa app.ia.api-key en application-local.properties.");
            case 403 -> new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Groq rechazó la consulta por permisos de la cuenta o del proyecto." + detalle);
            case 413 -> new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "El texto es demasiado largo para el modelo de IA.");
            case 429 -> new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Se alcanzó el límite por minuto de uso gratuito de Groq. Espera un minuto e intenta nuevamente.");
            default -> new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "El servicio de IA no está disponible en este momento (código " + estado + ")." + detalle);
        };
    }
}
