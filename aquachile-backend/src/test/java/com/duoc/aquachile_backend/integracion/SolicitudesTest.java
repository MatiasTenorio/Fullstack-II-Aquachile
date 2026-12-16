package com.duoc.aquachile_backend.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.duoc.aquachile_backend.auth.Usuario;
import com.duoc.aquachile_backend.entrevista.Entrevista;
import com.duoc.aquachile_backend.entrevista.EntrevistaRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

/**
 * Flujo completo de una solicitud de evaluacion: candidato, creacion con CV, filtros, cambio de
 * evaluador, entrevista, pausa, reanudacion, informe, finalizacion y cancelacion.
 */
class SolicitudesTest extends PruebaIntegracion {

    @Autowired
    private com.duoc.aquachile_backend.solicitud.SolicitudRepository solicitudRepository;

    @Autowired
    private EntrevistaRepository entrevistaRepository;

    private static String entrevista(Instant inicio, String modalidad, String ubicacion) {
        Map<String, Object> datos = new HashMap<>();
        datos.put("inicio", inicio.toString());
        datos.put("duracionMinutos", 60);
        datos.put("modalidad", modalidad);
        datos.put("ubicacion", ubicacion);
        return new tools.jackson.databind.json.JsonMapper().writeValueAsString(datos);
    }

    private static Instant manana(int hora) {
        return Instant.now().plus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS).plus(hora, ChronoUnit.HOURS);
    }

    private Long agendar(Usuario evaluador, Long solicitudId, Instant inicio) throws Exception {
        return ((Number) leer(mvc.perform(como(evaluador, post("/solicitudes/" + solicitudId + "/entrevistas"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(entrevista(inicio, "ONLINE", "https://meet.example/abc")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("EN_PROCESO"))
                .andReturn(), "$.entrevistas[0].id")).longValue();
    }

    private void cambiarEstado(Usuario evaluador, Long id, String estado, String motivo, int esperado) throws Exception {
        Map<String, Object> datos = new HashMap<>();
        datos.put("estado", estado);
        datos.put("motivo", motivo);
        if ("FINALIZADO".equals(estado)) {
            datos.put("resultado", "RECOMENDABLE");
        }
        mvc.perform(como(evaluador, patch("/solicitudes/" + id + "/estado")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(datos)))
                .andExpect(status().is(esperado));
    }

    @Test
    void administraCandidatos() throws Exception {
        Usuario analista = analista();
        Long id = crearCandidato(analista, "Rodrigo Prueba Candidato");

        mvc.perform(como(analista, get("/candidatos/" + id))).andExpect(jsonPath("$.nombre").value("Rodrigo Prueba Candidato"));
        mvc.perform(como(analista, get("/candidatos").param("nombre", "prueba candidato")))
                .andExpect(jsonPath("$[*].id", hasItem(id.intValue())));
        mvc.perform(como(analista, get("/candidatos"))).andExpect(jsonPath("$[*].id", hasItem(id.intValue())));

        mvc.perform(como(analista, put("/candidatos/" + id)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nombre", "Rodrigo Prueba Editado", "correo", "", "telefono", " "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correo").doesNotExist());
        mvc.perform(como(analista, put("/candidatos/" + id)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nombre", "Rodrigo Prueba Editado"))))
                .andExpect(status().isOk());

        Long otro = crearCandidato(analista, "Otra Persona Prueba");
        String correoOtro = leer(mvc.perform(como(analista, get("/candidatos/" + otro))).andReturn(), "$.correo");
        mvc.perform(como(analista, put("/candidatos/" + id)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nombre", "Duplicado", "correo", correoOtro.toUpperCase()))))
                .andExpect(status().isConflict());
        mvc.perform(como(analista, post("/candidatos")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nombre", "Duplicado", "correo", correoOtro))))
                .andExpect(status().isConflict());
        mvc.perform(como(analista, post("/candidatos")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nombre", " "))))
                .andExpect(status().isBadRequest());

        mvc.perform(como(analista, post("/candidatos/" + id + "/carpeta-drive")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));
        mvc.perform(como(analista, post("/candidatos/999999999/carpeta-drive"))).andExpect(status().isNotFound());

        mvc.perform(como(analista, delete("/candidatos/" + id))).andExpect(status().isNoContent());
        mvc.perform(como(analista, get("/candidatos/" + id))).andExpect(status().isNotFound());
    }

    @Test
    void creaLaSolicitudConCvYValidaLosDatos() throws Exception {
        Usuario analista = analista();
        Usuario evaluador = evaluador();
        Long candidatoId = crearCandidato(analista, "Valentina Prueba");

        // Cargo que no corresponde a la familia
        mvc.perform(como(analista, multipart("/solicitudes").file(archivoPdf("cv", "cv.pdf"))
                        .param("candidatoId", candidatoId.toString()).param("responsableId", evaluador.getId().toString())
                        .param("familiaCargo", "Jefatura").param("cargo", "Gruero")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El cargo no pertenece a la familia Jefatura"));
        mvc.perform(como(analista, multipart("/solicitudes").file(archivoPdf("cv", "cv.pdf"))
                        .param("candidatoId", candidatoId.toString()).param("responsableId", evaluador.getId().toString())
                        .param("familiaCargo", "No existe").param("cargo", "Gruero")))
                .andExpect(status().isBadRequest());
        // Sin CV, con un archivo que dice ser PDF pero no lo es y con formato no permitido
        mvc.perform(como(analista, multipart("/solicitudes")
                        .param("candidatoId", candidatoId.toString()).param("responsableId", evaluador.getId().toString())
                        .param("familiaCargo", "Operario Calificado").param("cargo", "Gruero")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("Debes adjuntar un archivo"));
        mvc.perform(como(analista, multipart("/solicitudes").file(new MockMultipartFile("cv", "cv.pdf", "application/pdf", "hola".getBytes()))
                        .param("candidatoId", candidatoId.toString()).param("responsableId", evaluador.getId().toString())
                        .param("familiaCargo", "Operario Calificado").param("cargo", "Gruero")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El contenido del archivo no corresponde a un .pdf valido"));
        mvc.perform(como(analista, multipart("/solicitudes").file(new MockMultipartFile("cv", "cv.exe", "application/octet-stream", "MZ".getBytes()))
                        .param("candidatoId", candidatoId.toString()).param("responsableId", evaluador.getId().toString())
                        .param("familiaCargo", "Operario Calificado").param("cargo", "Gruero")))
                .andExpect(status().isBadRequest());
        // Faltan datos del formulario
        mvc.perform(como(analista, multipart("/solicitudes").file(archivoPdf("cv", "cv.pdf"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.candidatoId").value("Selecciona un candidato"));
        // El responsable debe ser un evaluador activo
        mvc.perform(como(analista, multipart("/solicitudes").file(archivoPdf("cv", "cv.pdf"))
                        .param("candidatoId", candidatoId.toString()).param("responsableId", analista.getId().toString())
                        .param("familiaCargo", "Operario Calificado").param("cargo", "Gruero")))
                .andExpect(status().is4xxClientError());
        mvc.perform(como(analista, multipart("/solicitudes").file(archivoPdf("cv", "cv.pdf"))
                        .param("candidatoId", "999999999").param("responsableId", evaluador.getId().toString())
                        .param("familiaCargo", "Operario Calificado").param("cargo", "Gruero")))
                .andExpect(status().isNotFound());

        // DOCX valido (empieza con PK, como todo archivo zip)
        mvc.perform(como(analista, multipart("/solicitudes")
                        .file(new MockMultipartFile("cv", "cv.docx", "application/octet-stream", new byte[] {0x50, 0x4B, 3, 4}))
                        .param("candidatoId", candidatoId.toString()).param("responsableId", evaluador.getId().toString())
                        .param("familiaCargo", "Operario Calificado").param("cargo", "Gruero")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.cvDisponible").value(true))
                .andExpect(jsonPath("$.responsable.id").value(evaluador.getId()))
                .andExpect(jsonPath("$.historial[0].estadoNuevo").value("PENDIENTE"));

        // Un candidato con solicitudes no se puede eliminar
        mvc.perform(como(analista, delete("/candidatos/" + candidatoId))).andExpect(status().isConflict());
    }

    @Test
    void filtraLasSolicitudesYElEvaluadorSoloVeLasSuyas() throws Exception {
        Usuario analista = analista();
        Usuario evaluador = evaluador();
        Usuario otroEvaluador = evaluador();
        Long id = crearSolicitud(analista, evaluador);
        Long ajena = crearSolicitud(analista, otroEvaluador);
        String hoy = LocalDate.now(java.time.ZoneId.of("America/Santiago")).toString();

        mvc.perform(como(analista, get("/solicitudes").param("busqueda", "camila rojas prueba").param("estado", "PENDIENTE")
                        .param("familiaCargo", "técnico b c").param("cargo", "sala").param("nombreCandidato", "camila")
                        .param("responsableId", evaluador.getId().toString()).param("fechaDesde", "2020-01-01").param("fechaHasta", "2099-12-31")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(id.intValue())))
                .andExpect(jsonPath("$[*].id", not(hasItem(ajena.intValue()))));
        mvc.perform(como(analista, get("/solicitudes").param("fechaDesde", "2099-01-01")))
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(como(analista, get("/solicitudes").param("fechaHasta", hoy))).andExpect(status().isOk());
        mvc.perform(como(analista, get("/solicitudes").param("estado", "INVENTADO"))).andExpect(status().isBadRequest());

        mvc.perform(como(evaluador, get("/solicitudes")))
                .andExpect(jsonPath("$[*].id", hasItem(id.intValue())))
                .andExpect(jsonPath("$[*].id", not(hasItem(ajena.intValue()))));
        mvc.perform(como(evaluador, get("/solicitudes/" + ajena))).andExpect(status().isForbidden());
        mvc.perform(como(evaluador, get("/solicitudes/" + id)))
                .andExpect(jsonPath("$.candidato.nombre").value("Camila Rojas Prueba"))
                .andExpect(jsonPath("$.analista.id").value(analista.getId()));
        mvc.perform(como(analista, get("/solicitudes/999999999"))).andExpect(status().isNotFound());
    }

    @Test
    void cambiaDeEvaluadorYCancelaLaEntrevistaDelAnterior() throws Exception {
        Usuario analista = analista();
        Usuario evaluador = evaluador();
        Usuario nuevo = evaluador();
        Long id = crearSolicitud(analista, evaluador);
        agendar(evaluador, id, manana(10));

        mvc.perform(como(analista, patch("/solicitudes/" + id)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("responsableId", evaluador.getId()))))
                .andExpect(status().isOk());
        mvc.perform(como(analista, patch("/solicitudes/" + id)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("responsableId", nuevo.getId()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.responsable.id").value(nuevo.getId()))
                .andExpect(jsonPath("$.entrevistas[0].estado").value("CANCELADA"))
                .andExpect(jsonPath("$.historial[0].comentario").value(startsWith("Asignada a Evaluador de Prueba; se canceló")));
        mvc.perform(como(analista, patch("/solicitudes/" + id)).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.responsableId").exists());
        mvc.perform(como(evaluador, get("/solicitudes/" + id))).andExpect(status().isForbidden());

        cambiarEstado(nuevo, id, "CANCELADO", "El candidato desistió", 200);
        mvc.perform(como(analista, patch("/solicitudes/" + id)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("responsableId", evaluador.getId()))))
                .andExpect(status().isConflict());
    }

    @Test
    void recorreTodoElProcesoHastaFinalizarConInforme() throws Exception {
        Usuario analista = analista();
        Usuario evaluador = evaluador();
        Long id = crearSolicitud(analista, evaluador);

        // Pendiente -> En Proceso solo al agendar
        cambiarEstado(evaluador, id, "EN_PROCESO", null, 409);
        // El informe solo se sube en proceso
        mvc.perform(como(evaluador, multipart("/solicitudes/" + id + "/informe").file(archivoPdf("archivo", "informe.pdf"))))
                .andExpect(status().isConflict());

        // Entrevista: no en el pasado, no dos a la vez, no cruzada con otra del mismo evaluador
        mvc.perform(como(evaluador, post("/solicitudes/" + id + "/entrevistas")).contentType(MediaType.APPLICATION_JSON)
                        .content(entrevista(Instant.now().minus(1, ChronoUnit.HOURS), "ONLINE", null)))
                .andExpect(status().isBadRequest());
        mvc.perform(como(evaluador, post("/solicitudes/" + id + "/entrevistas")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"duracionMinutos\": 5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.inicio").exists());
        Long entrevistaId = agendar(evaluador, id, manana(10));
        mvc.perform(como(evaluador, post("/solicitudes/" + id + "/entrevistas")).contentType(MediaType.APPLICATION_JSON)
                        .content(entrevista(manana(15), "PRESENCIAL", "Oficina Puerto Montt")))
                .andExpect(status().isConflict());
        Long otra = crearSolicitud(analista, evaluador);
        mvc.perform(como(evaluador, post("/solicitudes/" + otra + "/entrevistas")).contentType(MediaType.APPLICATION_JSON)
                        .content(entrevista(manana(10).plus(30, ChronoUnit.MINUTES), "PRESENCIAL", " ")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("Ya tienes otra entrevista agendada en ese horario"));

        // Reprogramar
        mvc.perform(como(evaluador, put("/solicitudes/" + id + "/entrevistas/" + entrevistaId)).contentType(MediaType.APPLICATION_JSON)
                        .content(entrevista(manana(12), "PRESENCIAL", "Oficina Puerto Montt")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entrevistas[0].modalidad").value("PRESENCIAL"));
        mvc.perform(como(evaluador, put("/solicitudes/" + otra + "/entrevistas/" + entrevistaId)).contentType(MediaType.APPLICATION_JSON)
                        .content(entrevista(manana(12), "ONLINE", null)))
                .andExpect(status().isNotFound());

        // Agenda del calendario (rango valido, invertido y demasiado largo)
        String desde = Instant.now().toString();
        String hasta = Instant.now().plus(7, ChronoUnit.DAYS).toString();
        mvc.perform(como(evaluador, get("/entrevistas").param("desde", desde).param("hasta", hasta)))
                .andExpect(jsonPath("$[*].solicitudId", hasItem(id.intValue())));
        mvc.perform(como(analista, get("/entrevistas").param("desde", desde).param("hasta", hasta)))
                .andExpect(jsonPath("$[*].solicitudId", hasItem(id.intValue())));
        mvc.perform(como(evaluador, get("/entrevistas").param("desde", hasta).param("hasta", desde))).andExpect(status().isBadRequest());
        mvc.perform(como(evaluador, get("/entrevistas").param("desde", desde)
                .param("hasta", Instant.now().plus(90, ChronoUnit.DAYS).toString()))).andExpect(status().isBadRequest());

        // Listado con la fecha de la entrevista vigente
        mvc.perform(como(evaluador, get("/solicitudes").param("estado", "EN_PROCESO")))
                .andExpect(jsonPath("$[?(@.id == " + id + ")].entrevistaInicio").exists());

        // Pausa (con motivo) y reanudacion: vuelve a En Proceso
        cambiarEstado(evaluador, id, "EN_PAUSA", " ", 400);
        cambiarEstado(evaluador, id, "EN_PAUSA", "Candidato con licencia", 200);
        mvc.perform(como(evaluador, get("/solicitudes/" + id)))
                .andExpect(jsonPath("$.estado").value("EN_PAUSA"))
                .andExpect(jsonPath("$.estadoPrevio").value("EN_PROCESO"));
        cambiarEstado(evaluador, id, "FINALIZADO", null, 409);
        cambiarEstado(evaluador, id, "EN_PROCESO", "Retoma el proceso", 200);

        // Nueva entrevista y se marca realizada cuando ya ocurrio
        Long segunda = agendar(evaluador, id, manana(16));
        mvc.perform(como(evaluador, patch("/solicitudes/" + id + "/entrevistas/" + segunda + "/realizada")))
                .andExpect(status().isConflict());
        Entrevista guardada = entrevistaRepository.findById(segunda).orElseThrow();
        guardada.setInicio(Instant.now().minus(2, ChronoUnit.HOURS));
        guardada.setFin(Instant.now().minus(1, ChronoUnit.HOURS));
        mvc.perform(como(evaluador, patch("/solicitudes/" + id + "/entrevistas/" + segunda + "/realizada")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entrevistas[?(@.id == " + segunda + ")].estado", hasItem("REALIZADA")));
        mvc.perform(como(evaluador, patch("/solicitudes/" + id + "/entrevistas/" + segunda + "/realizada")))
                .andExpect(status().isConflict());

        // Informe: formato, contenido y reemplazo
        cambiarEstado(evaluador, id, "FINALIZADO", null, 409);
        mvc.perform(como(evaluador, get("/solicitudes/" + id + "/informe"))).andExpect(status().isNotFound());
        mvc.perform(como(evaluador, multipart("/solicitudes/" + id + "/informe")
                        .file(new MockMultipartFile("archivo", "informe.txt", "text/plain", "hola".getBytes()))))
                .andExpect(status().isBadRequest());
        mvc.perform(como(evaluador, multipart("/solicitudes/" + id + "/informe")
                        .file(new MockMultipartFile("archivo", "C:\\informes\\Informe <final>.pdf", "application/pdf", pdf("informe")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.informeNombreArchivo").value("Informe final.pdf"));
        mvc.perform(como(evaluador, multipart("/solicitudes/" + id + "/informe")
                        .file(new MockMultipartFile("archivo", "x".repeat(200) + ".doc", "application/msword",
                                new byte[] {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0}))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.informeNombreArchivo").value("x".repeat(156) + ".doc"));
        mvc.perform(como(analista, get("/solicitudes/" + id + "/informe")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString(".doc")));

        // CV: el analista lo reemplaza y ambos lo descargan
        mvc.perform(como(analista, multipart("/solicitudes/" + id + "/cv").file(archivoPdf("archivo", "cv-nuevo.pdf"))))
                .andExpect(status().isOk());
        mvc.perform(como(evaluador, get("/solicitudes/" + id + "/cv")))
                .andExpect(status().isOk())
                .andExpect(content().bytes(pdf("cv-nuevo.pdf")));

        // Sin resultado general no se puede finalizar
        mvc.perform(como(evaluador, patch("/solicitudes/" + id + "/estado")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("estado", "FINALIZADO"))))
                .andExpect(status().isBadRequest());
        cambiarEstado(evaluador, id, "FINALIZADO", "Informe entregado", 200);
        mvc.perform(como(evaluador, get("/solicitudes/" + id)))
                .andExpect(jsonPath("$.estado").value("FINALIZADO"))
                .andExpect(jsonPath("$.resultadoGeneralEtiqueta").value("Recomendable"))
                .andExpect(jsonPath("$.atrasada").value(false))
                .andExpect(jsonPath("$.informeDisponible").value(true));
        cambiarEstado(evaluador, id, "EN_PAUSA", "Ya no", 409);

        // Historial de acciones del evaluador
        Usuario admin = administrador();
        mvc.perform(como(admin, get("/usuarios/" + evaluador.getId() + "/acciones").param("categoria", "ENTREVISTAS")))
                .andExpect(jsonPath("$.acciones[*].tipo", hasItem("ENTREVISTA_REPROGRAMADA")));
    }

    @Test
    void pausarOCancelarAnulaLaEntrevistaYLaFinalizacionMarcaLaEntrevistaRealizada() throws Exception {
        Usuario analista = analista();
        Usuario evaluador = evaluador();
        Long id = crearSolicitud(analista, evaluador);
        agendar(evaluador, id, manana(9));

        cambiarEstado(evaluador, id, "CANCELADO", null, 400);
        cambiarEstado(evaluador, id, "EN_PAUSA", "Viaje del candidato", 200);
        mvc.perform(como(evaluador, get("/solicitudes/" + id)))
                .andExpect(jsonPath("$.entrevistas[0].estado").value("CANCELADA"));
        cambiarEstado(evaluador, id, "CANCELADO", "No continúa", 200);
        mvc.perform(como(evaluador, post("/solicitudes/" + id + "/entrevistas")).contentType(MediaType.APPLICATION_JSON)
                        .content(entrevista(manana(9), "ONLINE", null)))
                .andExpect(status().isConflict());
        mvc.perform(como(analista, get("/solicitudes/" + id + "/cv"))).andExpect(status().isOk());

        Long otra = crearSolicitud(analista, evaluador);
        agendar(evaluador, otra, manana(14));
        mvc.perform(como(evaluador, multipart("/solicitudes/" + otra + "/informe").file(archivoPdf("archivo", "informe.pdf"))))
                .andExpect(status().isOk());
        cambiarEstado(evaluador, otra, "FINALIZADO", null, 200);
        mvc.perform(como(evaluador, get("/solicitudes/" + otra)))
                .andExpect(jsonPath("$.entrevistas[0].estado").value("REALIZADA"));
    }

    @Test
    void elDashboardMuestraLosIndicadoresDeCadaRol() throws Exception {
        Usuario analista = analista();
        Usuario evaluador = evaluador();
        Long id = crearSolicitud(analista, evaluador);
        agendar(evaluador, id, manana(11));

        mvc.perform(como(analista, get("/dashboard")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCandidatos").isNumber())
                .andExpect(jsonPath("$.ofertasPublicadas").isNumber())
                .andExpect(jsonPath("$.proximasEntrevistas[*].solicitudId", hasItem(id.intValue())));
        mvc.perform(como(evaluador, get("/dashboard")))
                .andExpect(jsonPath("$.solicitudesPorEstado.EN_PROCESO").value(1))
                .andExpect(jsonPath("$.solicitudesSinInforme").value(1))
                .andExpect(jsonPath("$.totalCandidatos").doesNotExist());
        mvc.perform(como(administrador(), get("/dashboard")))
                .andExpect(jsonPath("$.usuariosPorRol.PROFESIONAL_EVALUADOR").isNumber())
                .andExpect(jsonPath("$.usuariosInactivos").isNumber());
    }

    @Test
    void laSolicitudInexistenteOSinCvDaNoEncontrado() throws Exception {
        Usuario analista = analista();
        mvc.perform(como(analista, get("/solicitudes/999999999/cv"))).andExpect(status().isNotFound());
        mvc.perform(como(analista, get("/solicitudes/abc"))).andExpect(status().isBadRequest());
        assertThat(analista.getId()).isNotNull();
    }

    @Test
    void laBitacoraRegistraObservacionesDelAnalistaYDelEvaluador() throws Exception {
        Usuario analista = analista();
        Usuario evaluador = evaluador();
        Long id = crearSolicitud(analista, evaluador);

        mvc.perform(como(analista, post("/solicitudes/" + id + "/observaciones")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("texto", "  El candidato pidió entrevista en la tarde  "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.historial[0].comentario").value("Observación: El candidato pidió entrevista en la tarde"));
        mvc.perform(como(evaluador, post("/solicitudes/" + id + "/observaciones")).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("texto", "Confirmado por teléfono")))).andExpect(status().isOk());
        mvc.perform(como(evaluador, post("/solicitudes/" + id + "/observaciones")).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("texto", " ")))).andExpect(status().isBadRequest());
        mvc.perform(como(evaluador(), post("/solicitudes/" + id + "/observaciones")).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("texto", "No es mía")))).andExpect(status().isForbidden());
    }

    @Test
    void laJefaturaConsultaIndicadoresYSolicitudesSinPoderModificar() throws Exception {
        Usuario analista = analista();
        Usuario evaluador = evaluador();
        Usuario jefatura = crearUsuario(com.duoc.aquachile_backend.auth.Rol.JEFATURA, "Jefatura de Prueba");
        Long id = crearSolicitud(analista, evaluador);
        agendar(evaluador, id, manana(9));
        // Una solicitud antigua y abierta queda atrasada
        Long antigua = crearSolicitud(analista, evaluador);
        solicitudRepository.findById(antigua).orElseThrow().setFechaSolicitud(java.time.LocalDate.now().minusDays(30));

        mvc.perform(como(jefatura, get("/gestion")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plazoDias").value(10))
                .andExpect(jsonPath("$.totales.solicitudes").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.atrasadas[*].solicitudId", hasItem(antigua.intValue())))
                .andExpect(jsonPath("$.porMes.length()").value(6));
        mvc.perform(como(jefatura, get("/gestion").param("evaluadorId", evaluador.getId().toString())))
                .andExpect(jsonPath("$.porEvaluador.length()").value(1))
                .andExpect(jsonPath("$.porEvaluador[0].nombre").value("Evaluador de Prueba"))
                .andExpect(jsonPath("$.porEvaluador[0].abiertas").value(2))
                .andExpect(jsonPath("$.porEvaluador[0].atrasadas").value(1))
                .andExpect(jsonPath("$.porEvaluador[0].entrevistasAgendadas").value(1))
                .andExpect(jsonPath("$.totales.atrasadas").value(1));
        mvc.perform(como(jefatura, get("/gestion").param("desde", "2030-01-01").param("hasta", "2030-12-31")))
                .andExpect(jsonPath("$.totales.solicitudes").value(0));
        mvc.perform(como(jefatura, get("/gestion").param("desde", "2030-01-01").param("hasta", "2029-12-31")))
                .andExpect(status().isBadRequest());

        // Consulta solicitudes, pero no las modifica ni descarga archivos privados
        mvc.perform(como(jefatura, get("/solicitudes"))).andExpect(status().isOk());
        mvc.perform(como(jefatura, get("/solicitudes/" + antigua))).andExpect(jsonPath("$.atrasada").value(true));
        mvc.perform(como(jefatura, get("/solicitudes/" + id + "/cv"))).andExpect(status().isForbidden());
        mvc.perform(como(jefatura, patch("/solicitudes/" + id + "/estado")).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("estado", "EN_PAUSA", "motivo", "x")))).andExpect(status().isForbidden());
        mvc.perform(como(jefatura, post("/solicitudes/" + id + "/observaciones")).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("texto", "x")))).andExpect(status().isForbidden());
        mvc.perform(como(jefatura, get("/dashboard"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.solicitudesPorEstado").exists());
        mvc.perform(como(evaluador, get("/gestion"))).andExpect(status().isForbidden());
    }
}
