package com.duoc.aquachile_backend.correo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Modo demostracion, direcciones protegidas y registro de resultados de cada envio. */
class ServicioCorreoTest {

    private final CorreoPrueba prueba = new CorreoPrueba();

    @Test
    void enviaYRegistraElResultado() {
        boolean ok = prueba.servicio(true, null).enviar(TipoCorreo.POSTULACION_RECIBIDA, "candidato@gmail.com", "Asunto", "Hola");

        assertThat(ok).isTrue();
        assertThat(prueba.enviados).extracting(CorreoPrueba.Enviado::para).containsExactly("candidato@gmail.com");
        assertThat(prueba.registros).singleElement().satisfies(r -> {
            assertThat(r.getEstado()).isEqualTo(EstadoEnvio.ENVIADO);
            assertThat(r.getTipo()).isEqualTo(TipoCorreo.POSTULACION_RECIBIDA);
            assertThat(r.getEntregadoA()).isEqualTo("candidato@gmail.com");
            assertThat(r.getProveedor()).isEqualTo("resend");
        });
    }

    @Test
    void enModoDemostracionEntregaTodoALaCuentaDeResendIndicandoElDestinatario() {
        ServicioCorreo servicio = prueba.servicio(true, "demo@duocuc.cl");

        servicio.enviar(TipoCorreo.SOLICITUD_ASIGNADA, "evaluador@aquachile.cl", "Asignada", "Texto original");

        assertThat(prueba.enviados).singleElement().satisfies(e -> {
            assertThat(e.para()).isEqualTo("demo@duocuc.cl");
            assertThat(e.texto()).contains("[Modo demostración]", "evaluador@aquachile.cl", "Texto original");
        });
        assertThat(prueba.registros.get(0).getDestinatario()).isEqualTo("evaluador@aquachile.cl");
        assertThat(prueba.registros.get(0).getEntregadoA()).isEqualTo("demo@duocuc.cl");
    }

    @Test
    void sinModoDemostracionNoEnviaAlDominioCorporativoNiADireccionesDePrueba() {
        ServicioCorreo servicio = prueba.servicio(true, " ");

        assertThat(servicio.enviar(TipoCorreo.SOLICITUD_CREADA, "analista@aquachile.cl", "A", "T")).isFalse();
        assertThat(servicio.enviar(TipoCorreo.SOLICITUD_CREADA, "x@rrhh.aquachile.cl", "A", "T")).isFalse();
        assertThat(servicio.enviar(TipoCorreo.SOLICITUD_CREADA, "admin@aquachile.cl", "A", "T")).isFalse();
        assertThat(servicio.enviar(TipoCorreo.SOLICITUD_CREADA, "x@localhost", "A", "T")).isFalse();

        assertThat(prueba.enviados).isEmpty();
        assertThat(prueba.registros).extracting(CorreoEnviado::getEstado).containsOnly(EstadoEnvio.OMITIDO);
    }

    @Test
    void enModoConsolaMuestraTodoYNoOmiteNada() {
        prueba.servicio(false, null).enviar(TipoCorreo.CODIGO_PASSWORD, "analista@aquachile.cl", "Código", "123456");

        assertThat(prueba.enviados).hasSize(1);
        assertThat(prueba.registros.get(0).getProveedor()).isEqualTo("consola");
    }

    @Test
    void unErrorDelProveedorQuedaRegistradoYNoSePropaga() {
        boolean ok = prueba.servicio(true, null).enviar(TipoCorreo.POSTULACION_NUEVA, "falla@gmail.com", "x".repeat(400), "T");

        assertThat(ok).isFalse();
        assertThat(prueba.registros).singleElement().satisfies(r -> {
            assertThat(r.getEstado()).isEqualTo(EstadoEnvio.ERROR);
            assertThat(r.getDetalle()).contains("403");
            assertThat(r.getAsunto()).hasSize(300);
        });
    }

    @Test
    void sinDestinatarioNoHaceNadaYSiFallaElRegistroElEnvioSigueValiendo() {
        assertThat(prueba.servicio(true, null).enviar(TipoCorreo.POSTULACION_NUEVA, " ", "A", "T")).isFalse();
        assertThat(prueba.servicio(true, null).enviar(TipoCorreo.POSTULACION_NUEVA, null, "A", "T")).isFalse();

        CorreoEnviadoRepository roto = org.mockito.Mockito.mock(CorreoEnviadoRepository.class);
        org.mockito.Mockito.when(roto.save(org.mockito.ArgumentMatchers.any())).thenThrow(new IllegalStateException("BD caída"));
        ServicioCorreo servicio = new ServicioCorreo(prueba.enviador, roto,
                org.mockito.Mockito.mock(org.springframework.transaction.PlatformTransactionManager.class), true, "resend", null, "aquachile.cl");
        assertThat(servicio.enviar(TipoCorreo.POSTULACION_NUEVA, "ok@gmail.com", "A", "T")).isTrue();
    }

    @Test
    void laPlantillaEscapaElTextoYConvierteLosEnlaces() {
        String html = PlantillaCorreo.html("Asunto <b>", "Hola <Ana> & equipo\nlínea 2\n\nVer: https://aquachile.test/x?a=1");

        assertThat(html).contains("Asunto &lt;b&gt;", "Hola &lt;Ana&gt; &amp; equipo<br>línea 2",
                "<a href=\"https://aquachile.test/x?a=1\"", "No respondas este mensaje");
        assertThat(html).doesNotContain("<Ana>");
    }
}
