package com.duoc.aquachile_backend.ia;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** El texto que sale hacia la IA no debe llevar datos que identifiquen a la persona. */
class AnonimizadorTest {

    private static final String CV = """
            Valentina Muñoz Soto
            valentina.munoz@correo.test | +56 9 8765 4321 | https://linkedin.com/in/vmunoz
            RUT: 18.765.432-1
            Fecha de nacimiento: 03/04/1995
            Edad: 31 años
            Nació en Osorno
            Estado civil: soltera

            Técnico en Acuicultura. Valentina trabajó en Piscicultura Río Sur (Munoz es su apellido).
            2019 - 2023 Operadora sala de control.
            Dirección de proyectos de mejora continua.
            """;

    @Test
    void ocultaCorreoTelefonoEnlaceYRut() {
        Anonimizador.Resultado r = Anonimizador.anonimizar(CV, null);

        assertThat(r.texto()).doesNotContain("valentina.munoz@correo.test", "8765 4321", "linkedin", "18.765.432-1")
                .contains("[CORREO]", "[TELEFONO]", "[ENLACE]");
    }

    @Test
    void ocultaLineasConDatosPersonales() {
        Anonimizador.Resultado r = Anonimizador.anonimizar(CV, null);

        assertThat(r.texto()).doesNotContain("1995", "31 años", "Osorno", "soltera").contains("[DATO PERSONAL OMITIDO]");
    }

    @Test
    void ocultaElNombreConYSinTildes() {
        Anonimizador.Resultado r = Anonimizador.anonimizar(CV, "Valentina Muñoz Soto");

        assertThat(r.texto()).doesNotContain("Valentina", "Muñoz", "Munoz", "Soto").startsWith("[CANDIDATO]");
        assertThat(r.datosOcultados()).isGreaterThanOrEqualTo(10);
    }

    @Test
    void reconoceNombresQueEmpiezanOTerminanConTilde() {
        Anonimizador.Resultado r = Anonimizador.anonimizar("Ángela Ruiz trabajó con José. Firma: ANGELA RUIZ, Jose", "Ángela Ruiz José");

        assertThat(r.texto()).isEqualTo("[CANDIDATO] trabajó con [CANDIDATO]. Firma: [CANDIDATO], [CANDIDATO]");
    }

    @Test
    void ocultaElNombreDelEncabezadoAunqueNoCoincidaConElRegistrado() {
        String cv = "\n  Camilo Andrés Pérez Lagos\nGruero. Camilo trabajó 7 años en Puerto Chacabuco.";

        Anonimizador.Resultado r = Anonimizador.anonimizar(cv, "Otro Nombre");

        assertThat(r.texto()).isEqualTo("[CANDIDATO]\nGruero. [CANDIDATO] trabajó 7 años en Puerto Chacabuco.");
    }

    @Test
    void noConfundeTitulosConNombres() {
        assertThat(Anonimizador.nombreEnEncabezado("CURRICULUM VITAE\nAna Soto")).isNull();
        assertThat(Anonimizador.nombreEnEncabezado("Perfil Profesional")).isNull();
        assertThat(Anonimizador.nombreEnEncabezado("Técnico en acuicultura")).isNull();
        assertThat(Anonimizador.nombreEnEncabezado("Juan")).isNull();
        assertThat(Anonimizador.nombreEnEncabezado("Ana 2024 Soto")).isNull();
        assertThat(Anonimizador.nombreEnEncabezado("María José de la Fuente")).isEqualTo("María José de la Fuente");
        assertThat(Anonimizador.nombreEnEncabezado("  \n ")).isNull();
    }

    @Test
    void mantieneLaInformacionUtilParaEvaluar() {
        Anonimizador.Resultado r = Anonimizador.anonimizar(CV, "Valentina Muñoz Soto");

        assertThat(r.texto()).contains("2019 - 2023 Operadora sala de control", "Dirección de proyectos de mejora continua",
                "Técnico en Acuicultura", "Piscicultura Río Sur");
    }

    @Test
    void noConfundeNumerosCortosConTelefonos() {
        Anonimizador.Resultado r = Anonimizador.anonimizar("Turnos 7x7, 120 horas de curso, año 2021.", null);

        assertThat(r.texto()).isEqualTo("Turnos 7x7, 120 horas de curso, año 2021.");
        assertThat(r.datosOcultados()).isZero();
    }

    @Test
    void ignoraPalabrasCortasDelNombreYTextoVacio() {
        assertThat(Anonimizador.anonimizar("Trabajo de la empresa", "Ana de la Fuente").texto()).isEqualTo("Trabajo de la empresa");
        assertThat(Anonimizador.anonimizar(null, "Ana").texto()).isEmpty();
    }
}
