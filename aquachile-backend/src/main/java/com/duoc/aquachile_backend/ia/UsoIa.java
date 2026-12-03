package com.duoc.aquachile_backend.ia;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Lleva la cuenta del uso diario de Groq para avisar antes de agotar el plan gratuito.
 *
 * Groq informa en cada respuesta las consultas diarias que quedan (cabeceras x-ratelimit-*), pero no
 * los tokens diarios, que en el plan gratuito suelen ser el limite que se alcanza primero. Por eso los
 * tokens se suman aqui con lo que Groq reporta en cada respuesta. Es una estimacion: parte de cero
 * cada dia (UTC) y cuando el servidor se reinicia, y no ve el uso que otro servidor haga con la misma clave.
 */
@Component
public class UsoIa {

    static final int UMBRAL_ALTO = 80;

    private final long limiteTokens;
    private final Clock reloj;

    private LocalDate dia;
    private long tokensHoy;
    private Integer limiteConsultas;
    private Integer consultasRestantes;
    private Instant agotadoHasta;

    @Autowired
    public UsoIa(@Value("${app.ia.limite-tokens-dia:200000}") long limiteTokens) {
        this(limiteTokens, Clock.systemUTC());
    }

    UsoIa(long limiteTokens, Clock reloj) {
        this.limiteTokens = limiteTokens;
        this.reloj = reloj;
        this.dia = LocalDate.now(reloj.withZone(ZoneOffset.UTC));
    }

    /** Despues de cada respuesta de Groq: tokens que uso y, si vienen, las consultas diarias que quedan. */
    public synchronized void registrar(long tokens, Integer limite, Integer restantes) {
        cambiarDeDiaSiCorresponde();
        tokensHoy += Math.max(0, tokens);
        if (limite != null && restantes != null) {
            limiteConsultas = limite;
            consultasRestantes = restantes;
        }
    }

    /** Groq respondio que se alcanzo el limite diario: no acepta consultas hasta que pase la espera. */
    public synchronized void limiteAlcanzado(Duration espera) {
        cambiarDeDiaSiCorresponde();
        agotadoHasta = Instant.now(reloj).plus(espera);
    }

    /** Si hay que esperar porque se agoto el limite diario, cuanto falta; si no, null. */
    public synchronized Duration esperaPendiente() {
        if (agotadoHasta == null) {
            return null;
        }
        Duration falta = Duration.between(Instant.now(reloj), agotadoHasta);
        if (falta.isNegative() || falta.isZero()) {
            agotadoHasta = null;
            return null;
        }
        return falta;
    }

    public synchronized UsoIaResponse resumen() {
        cambiarDeDiaSiCorresponde();
        Duration espera = esperaPendiente();
        int porTokens = limiteTokens > 0 ? (int) Math.min(100, tokensHoy * 100 / limiteTokens) : 0;
        int porConsultas = limiteConsultas != null && limiteConsultas > 0
                ? (int) Math.min(100, (limiteConsultas - consultasRestantes) * 100L / limiteConsultas) : 0;
        int porcentaje = espera != null ? 100 : Math.max(porTokens, porConsultas);
        String nivel = espera != null ? "AGOTADO" : porcentaje >= UMBRAL_ALTO ? "ALTO" : "NORMAL";
        return new UsoIaResponse(tokensHoy, limiteTokens, consultasRestantes, limiteConsultas, porcentaje, nivel,
                espera == null ? null : Instant.now(reloj).plus(espera));
    }

    private void cambiarDeDiaSiCorresponde() {
        LocalDate hoy = LocalDate.now(reloj.withZone(ZoneOffset.UTC));
        if (!hoy.equals(dia)) {
            dia = hoy;
            tokensHoy = 0;
            limiteConsultas = null;
            consultasRestantes = null;
        }
    }

    /** "2 h 15 min", "40 min" o "menos de 1 min", para los mensajes. */
    static String describir(Duration espera) {
        long minutos = (long) Math.ceil(espera.toSeconds() / 60.0);
        if (minutos < 1) {
            return "menos de 1 min";
        }
        if (minutos < 60) {
            return minutos + " min";
        }
        long horas = minutos / 60;
        long resto = minutos % 60;
        return resto == 0 ? horas + " h" : horas + " h " + resto + " min";
    }
}
