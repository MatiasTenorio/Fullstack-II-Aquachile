package com.duoc.aquachile_backend.ia;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/** Cuenta del uso diario de la IA y niveles de aviso. */
class UsoIaTest {

    /** Reloj que se puede adelantar. */
    private static final class Reloj extends Clock {
        private Instant ahora;

        Reloj(String inicio) {
            ahora = Instant.parse(inicio);
        }

        void avanzar(Duration tiempo) {
            ahora = ahora.plus(tiempo);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zona) {
            return this;
        }

        @Override
        public Instant instant() {
            return ahora;
        }
    }

    @Test
    void sinUsoElNivelEsNormal() {
        UsoIaResponse uso = new UsoIa(200000).resumen();

        assertThat(uso.nivel()).isEqualTo("NORMAL");
        assertThat(uso.porcentaje()).isZero();
        assertThat(uso.consultasRestantes()).isNull();
        assertThat(uso.disponibleDesde()).isNull();
    }

    @Test
    void avisaAlLlegarAl80PorCientoDeLosTokensODeLasConsultas() {
        UsoIa porTokens = new UsoIa(1000);
        porTokens.registrar(500, null, null);
        assertThat(porTokens.resumen().nivel()).isEqualTo("NORMAL");
        porTokens.registrar(300, 1000, 990);
        assertThat(porTokens.resumen()).extracting(UsoIaResponse::nivel, UsoIaResponse::porcentaje, UsoIaResponse::tokensUsados)
                .containsExactly("ALTO", 80, 800L);

        UsoIa porConsultas = new UsoIa(1000000);
        porConsultas.registrar(10, 1000, 100);
        assertThat(porConsultas.resumen()).extracting(UsoIaResponse::nivel, UsoIaResponse::porcentaje,
                        UsoIaResponse::consultasRestantes, UsoIaResponse::limiteConsultas)
                .containsExactly("ALTO", 90, 100, 1000);
        // Tokens negativos o mas de la cuenta no rompen el calculo
        porConsultas.registrar(-5, null, null);
        assertThat(new UsoIa(0).resumen().porcentaje()).isZero();
    }

    @Test
    void alAgotarseEsperaHastaQueGroqLoRenueve() {
        Reloj reloj = new Reloj("2026-12-03T15:00:00Z");
        UsoIa uso = new UsoIa(200000, reloj);

        uso.limiteAlcanzado(Duration.ofMinutes(30));
        assertThat(uso.esperaPendiente()).isEqualTo(Duration.ofMinutes(30));
        assertThat(uso.resumen()).extracting(UsoIaResponse::nivel, UsoIaResponse::porcentaje, UsoIaResponse::disponibleDesde)
                .containsExactly("AGOTADO", 100, Instant.parse("2026-12-03T15:30:00Z"));

        reloj.avanzar(Duration.ofMinutes(31));
        assertThat(uso.esperaPendiente()).isNull();
        assertThat(uso.resumen().nivel()).isEqualTo("NORMAL");
    }

    @Test
    void elConteoParteDeCeroCadaDia() {
        Reloj reloj = new Reloj("2026-12-03T23:50:00Z");
        UsoIa uso = new UsoIa(1000, reloj);
        uso.registrar(900, 1000, 10);
        assertThat(uso.resumen().nivel()).isEqualTo("ALTO");

        reloj.avanzar(Duration.ofMinutes(20));
        assertThat(uso.resumen()).extracting(UsoIaResponse::tokensUsados, UsoIaResponse::consultasRestantes)
                .containsExactly(0L, null);
    }

    @Test
    void describeLaEspera() {
        assertThat(UsoIa.describir(Duration.ofSeconds(20))).isEqualTo("1 min");
        assertThat(UsoIa.describir(Duration.ZERO)).isEqualTo("menos de 1 min");
        assertThat(UsoIa.describir(Duration.ofMinutes(45))).isEqualTo("45 min");
        assertThat(UsoIa.describir(Duration.ofMinutes(120))).isEqualTo("2 h");
        assertThat(UsoIa.describir(Duration.ofMinutes(135))).isEqualTo("2 h 15 min");
    }
}
