package com.duoc.aquachile_backend.integracion;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.duoc.aquachile_backend.auth.Usuario;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

/** Ofertas laborales, portal publico de empleos, postulaciones y analisis de CV con IA. */
class OfertasYPostulacionesTest extends PruebaIntegracion {

    private static final String RESPUESTA_IA = """
            {"resumen": "Operadora con experiencia en sala de control.",
             "fortalezas": ["SCADA"], "brechas": ["Sin primeros auxilios"],
             "criterios": [{"id": "requisitos", "puntaje": 80, "evidencia": "Tecnico"},
                           {"id": "experiencia", "puntaje": 70, "evidencia": "4 anos"},
                           {"id": "formacion", "puntaje": 60, "evidencia": "Curso"},
                           {"id": "competencias", "puntaje": 50, "evidencia": "Turnos"}],
             "preguntas": [{"pregunta": "¿Como actuas ante una alarma?", "objetivo": "Emergencias"}]}
            """;
    private static final String TEXTO_CV = "Valentina Soto\nvalentina@correo.test\nTecnico en Acuicultura con cuatro anos "
            + "de experiencia como operadora de sala de control en pisciculturas del sur de Chile.";

    private Map<String, Object> oferta(String cargo, String familia) {
        Map<String, Object> datos = new HashMap<>();
        datos.put("cargo", cargo);
        datos.put("familiaCargo", familia);
        datos.put("ubicacion", "Puerto Montt");
        datos.put("modalidad", "PRESENCIAL");
        datos.put("cupos", 2);
        datos.put("descripcion", "Operar la sala de control de la piscicultura.");
        datos.put("funciones", "- Monitorear parametros\n\n• Registrar turnos\n");
        datos.put("requisitos", "* Tecnico en acuicultura");
        datos.put("beneficios", "Casino");
        datos.put("sueldoMin", 900000);
        datos.put("sueldoMax", 1100000);
        return datos;
    }

    private Long crearOferta(Usuario usuario) throws Exception {
        return leerId(mvc.perform(como(usuario, post("/ofertas")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(oferta("Operador Sala Control", "Técnico B C"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("BORRADOR"))
                .andExpect(jsonPath("$.funciones").value("Monitorear parametros\nRegistrar turnos"))
                .andReturn());
    }

    private void publicar(Usuario usuario, Long id, boolean publicada, int esperado) throws Exception {
        mvc.perform(como(usuario, patch("/ofertas/" + id + "/publicacion")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("publicada", publicada))))
                .andExpect(status().is(esperado));
    }

    private MockMultipartHttpServletRequestBuilder postulacion(Long ofertaId, String correo, MockMultipartFile cv) {
        MockMultipartHttpServletRequestBuilder peticion = multipart("/public/ofertas/" + ofertaId + "/postulaciones");
        if (cv != null) {
            peticion.file(cv);
        }
        return peticion.param("nombre", "Valentina Soto Prueba").param("correo", correo)
                .param("telefono", "+56 9 8765 4321").param("aceptaTerminos", "true");
    }

    private Long postular(Long ofertaId, String correo) throws Exception {
        return leerId(mvc.perform(postulacion(ofertaId, correo, archivoPdf("cv", "mi-cv.pdf")))
                .andExpect(status().isCreated())
                .andReturn());
    }

    @Test
    void administraOfertasYLasPublicaEnElPortal() throws Exception {
        Usuario analista = analista();
        Usuario admin = administrador();
        Long id = crearOferta(admin);

        // Validaciones
        Map<String, Object> invalida = oferta("Gruero", "Jefatura");
        mvc.perform(como(analista, post("/ofertas")).contentType(MediaType.APPLICATION_JSON).content(json(invalida)))
                .andExpect(status().isBadRequest());
        Map<String, Object> sueldo = oferta("Gruero", "Operario Calificado");
        sueldo.put("sueldoMax", 100);
        mvc.perform(como(analista, post("/ofertas")).contentType(MediaType.APPLICATION_JSON).content(json(sueldo)))
                .andExpect(status().isBadRequest());
        mvc.perform(como(analista, post("/ofertas")).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos").exists());

        // En borrador no aparece en el portal
        mvc.perform(get("/public/ofertas/" + id)).andExpect(status().isNotFound());
        publicar(analista, id, false, 409);
        publicar(analista, id, true, 200);
        publicar(analista, id, true, 409);
        mvc.perform(get("/public/ofertas").param("busqueda", "sala control").param("familiaCargo", "Técnico B C").param("modalidad", "PRESENCIAL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(id.intValue())))
                .andExpect(jsonPath("$[*].postulaciones", everyItem(is((Object) null))));
        mvc.perform(get("/public/ofertas/" + id))
                .andExpect(jsonPath("$.sueldoMin").value(900000))
                .andExpect(jsonPath("$.fechaPublicacion").exists());

        // Edicion y filtros internos
        Map<String, Object> editada = oferta("Monitor Producción", "Técnico B C");
        editada.put("modalidad", "HIBRIDA");
        editada.put("sueldoMax", null);
        mvc.perform(como(analista, put("/ofertas/" + id)).contentType(MediaType.APPLICATION_JSON).content(json(editada)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cargo").value("Monitor Producción"));
        mvc.perform(como(analista, get("/ofertas").param("estado", "PUBLICADA").param("modalidad", "HIBRIDA")
                        .param("busqueda", "monitor").param("familiaCargo", "Técnico B C")))
                .andExpect(jsonPath("$[*].id", hasItem(id.intValue())))
                .andExpect(jsonPath("$[?(@.id == " + id + ")].postulaciones", hasItem(0)));
        mvc.perform(como(admin, get("/ofertas/" + id))).andExpect(status().isOk());
        mvc.perform(como(admin, get("/ofertas/999999999"))).andExpect(status().isNotFound());

        // Retirar y eliminar
        publicar(admin, id, false, 200);
        mvc.perform(get("/public/ofertas/" + id)).andExpect(status().isNotFound());
        mvc.perform(como(admin, delete("/ofertas/" + id))).andExpect(status().isNoContent());
        mvc.perform(como(admin, get("/ofertas/" + id))).andExpect(status().isNotFound());

        // El evaluador no administra ofertas
        mvc.perform(como(evaluador(), get("/ofertas"))).andExpect(status().isForbidden());
    }

    @Test
    void elPostulanteEnviaSuCvYElAnalistaCreaLaSolicitud() throws Exception {
        Usuario analista = analista();
        Usuario evaluador = evaluador();
        Long ofertaId = crearOferta(analista);
        publicar(analista, ofertaId, true, 200);
        String correo = "postulante-" + System.nanoTime() + "@correo.test";

        // Validaciones del formulario publico
        mvc.perform(postulacion(ofertaId, correo, null)).andExpect(status().isBadRequest());
        mvc.perform(multipart("/public/ofertas/" + ofertaId + "/postulaciones").file(archivoPdf("cv", "cv.pdf"))
                        .param("nombre", "").param("correo", "malo").param("telefono", "12").param("aceptaTerminos", "false"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.aceptaTerminos").exists());
        mvc.perform(postulacion(999999999L, correo, archivoPdf("cv", "cv.pdf"))).andExpect(status().isNotFound());

        Long postulacionId = postular(ofertaId, correo);
        // No puede postular dos veces a la misma oferta (aunque cambie mayusculas)
        mvc.perform(postulacion(ofertaId, correo.toUpperCase(), archivoPdf("cv", "cv.pdf"))).andExpect(status().isConflict());

        mvc.perform(como(analista, get("/postulaciones").param("ofertaId", ofertaId.toString())
                        .param("estado", "RECIBIDA").param("busqueda", "valentina")))
                .andExpect(jsonPath("$[*].id", hasItem(postulacionId.intValue())));
        mvc.perform(como(analista, get("/postulaciones/" + postulacionId)))
                .andExpect(jsonPath("$.candidato.correo").value(correo))
                .andExpect(jsonPath("$.oferta.id").value(ofertaId));
        mvc.perform(como(analista, get("/postulaciones/" + postulacionId + "/cv")))
                .andExpect(status().isOk())
                .andExpect(content().bytes(pdf("mi-cv.pdf")));
        mvc.perform(como(analista, get("/postulaciones/999999999"))).andExpect(status().isNotFound());
        mvc.perform(como(evaluador, get("/postulaciones"))).andExpect(status().isForbidden());

        // La oferta con postulaciones no se puede eliminar
        mvc.perform(como(analista, delete("/ofertas/" + ofertaId))).andExpect(status().isConflict());

        // Crear la solicitud desde la postulacion
        Number solicitudId = leer(mvc.perform(como(analista, post("/postulaciones/" + postulacionId + "/solicitud"))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("responsableId", evaluador.getId()))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cargo").value("Operador Sala Control"))
                .andExpect(jsonPath("$.cvDisponible").value(true))
                .andReturn(), "$.id");
        mvc.perform(como(analista, get("/postulaciones/" + postulacionId)))
                .andExpect(jsonPath("$.estado").value("EN_EVALUACION"))
                .andExpect(jsonPath("$.solicitudId").value(solicitudId));
        mvc.perform(como(analista, post("/postulaciones/" + postulacionId + "/solicitud"))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("responsableId", evaluador.getId()))))
                .andExpect(status().isConflict());
        mvc.perform(como(analista, post("/postulaciones/" + postulacionId + "/descarte"))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("motivo", "No"))))
                .andExpect(status().isConflict());

        // El mismo correo en otra oferta reutiliza al candidato
        Long otraOferta = crearOferta(analista);
        publicar(analista, otraOferta, true, 200);
        Long segunda = postular(otraOferta, correo);
        mvc.perform(como(analista, get("/postulaciones/" + segunda)))
                .andExpect(jsonPath("$.postulacionesDelCandidato").value(2));
    }

    @Test
    void cadaPostulacionTieneSuCarpetaPrivadaConCvInformeYAnotaciones() throws Exception {
        Usuario analista = analista();
        Usuario evaluador = evaluador();
        Long ofertaId = crearOferta(analista);
        publicar(analista, ofertaId, true, 200);
        Long postulacionId = postular(ofertaId, "carpeta-" + System.nanoTime() + "@correo.test");

        // La carpeta se crea sola: nombre del postulante + codigo unico, asociada a la oferta
        String codigo = leer(mvc.perform(como(analista, get("/postulaciones/" + postulacionId + "/carpeta")))
                .andExpect(jsonPath("$.codigo").value(org.hamcrest.Matchers.matchesPattern("AQ-[2-9A-Z]{6}")))
                .andExpect(jsonPath("$.nombre").value(org.hamcrest.Matchers.startsWith("Valentina Soto Prueba - AQ-")))
                .andExpect(jsonPath("$.oferta").value("Operador Sala Control"))
                .andExpect(jsonPath("$.archivos[0].tipo").value("CV"))
                .andReturn(), "$.codigo");
        mvc.perform(get("/postulaciones/" + postulacionId + "/carpeta")).andExpect(status().isUnauthorized());
        mvc.perform(como(evaluador, get("/postulaciones/" + postulacionId + "/carpeta"))).andExpect(status().isForbidden());

        // La solicitud usa la misma carpeta y el mismo CV
        Number solicitudId = leer(mvc.perform(como(analista, post("/postulaciones/" + postulacionId + "/solicitud"))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("responsableId", evaluador.getId()))))
                .andExpect(jsonPath("$.carpetaCodigo").value(codigo))
                .andReturn(), "$.id");
        String ruta = "/solicitudes/" + solicitudId;
        mvc.perform(como(evaluador, get(ruta + "/carpeta"))).andExpect(jsonPath("$.codigo").value(codigo));
        mvc.perform(como(evaluador(), get(ruta + "/carpeta"))).andExpect(status().isForbidden());

        // Anotaciones de la entrevista: requieren la solicitud en proceso y la autorizacion del candidato
        MockMultipartFile notas = new MockMultipartFile("archivo", "notas.txt", "text/plain",
                "Notas de la entrevista con el candidato".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        mvc.perform(como(evaluador, multipart(ruta + "/anotaciones").file(notas).param("autorizado", "true")))
                .andExpect(status().isConflict());
        mvc.perform(como(evaluador, post(ruta + "/entrevistas")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inicio\":\"" + java.time.Instant.now().plus(2, java.time.temporal.ChronoUnit.DAYS)
                                + "\",\"duracionMinutos\":45,\"modalidad\":\"PRESENCIAL\",\"ubicacion\":\"Oficina\"}"))
                .andExpect(status().isCreated());
        mvc.perform(como(evaluador, multipart(ruta + "/anotaciones").file(notas)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value(org.hamcrest.Matchers.containsString("autorizó")));
        MockMultipartFile binario = new MockMultipartFile("archivo", "notas.txt", "text/plain", new byte[] {0, 1, 2});
        mvc.perform(como(evaluador, multipart(ruta + "/anotaciones").file(binario).param("autorizado", "true")))
                .andExpect(status().isBadRequest());
        mvc.perform(como(analista, multipart(ruta + "/anotaciones").file(notas).param("autorizado", "true")))
                .andExpect(status().isForbidden());
        mvc.perform(como(evaluador, get(ruta + "/anotaciones"))).andExpect(status().isNotFound());
        mvc.perform(como(evaluador, multipart(ruta + "/anotaciones").file(notas).param("autorizado", "true")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anotacionesDisponible").value(true))
                .andExpect(jsonPath("$.anotacionesAutorizadasEn").exists());
        mvc.perform(como(evaluador, multipart(ruta + "/anotaciones").file(notas).param("autorizado", "true")))
                .andExpect(status().isOk());
        mvc.perform(como(analista, get(ruta + "/anotaciones")))
                .andExpect(status().isOk())
                .andExpect(content().string("Notas de la entrevista con el candidato"));
        mvc.perform(como(analista, get("/postulaciones/" + postulacionId + "/carpeta")))
                .andExpect(jsonPath("$.archivos[*].tipo", hasItem("ANOTACIONES")));
    }

    @Test
    void unaSolicitudSinPostulacionCreaSuPropiaCarpetaAlSubirArchivos() throws Exception {
        Usuario evaluador = evaluador();
        Long id = crearSolicitud(analista(), evaluador);
        mvc.perform(como(evaluador, get("/solicitudes/" + id + "/carpeta")))
                .andExpect(jsonPath("$.codigo").value(org.hamcrest.Matchers.startsWith("AQ-")))
                .andExpect(jsonPath("$.oferta").doesNotExist())
                .andExpect(jsonPath("$.archivos[0].tipo").value("CV"));
    }

    @Test
    void descartaYReabreUnaPostulacion() throws Exception {
        Usuario analista = analista();
        Long ofertaId = crearOferta(analista);
        publicar(analista, ofertaId, true, 200);
        Long id = postular(ofertaId, "descarte-" + System.nanoTime() + "@correo.test");

        mvc.perform(como(analista, post("/postulaciones/" + id + "/reapertura"))).andExpect(status().isConflict());
        mvc.perform(como(analista, post("/postulaciones/" + id + "/descarte")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("motivo", " "))))
                .andExpect(status().isBadRequest());
        mvc.perform(como(analista, post("/postulaciones/" + id + "/descarte")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("motivo", "No cumple requisitos"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("DESCARTADA"))
                .andExpect(jsonPath("$.motivoDescarte").value("No cumple requisitos"));
        mvc.perform(como(analista, post("/postulaciones/" + id + "/solicitud")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("responsableId", 1))))
                .andExpect(status().isConflict());
        mvc.perform(como(analista, post("/postulaciones/" + id + "/reapertura")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("RECIBIDA"));
        mvc.perform(como(analista, get("/postulaciones").param("estado", "DESCARTADA")))
                .andExpect(jsonPath("$[*].id", not(hasItem(id.intValue()))));
        mvc.perform(como(analista, get("/dashboard"))).andExpect(jsonPath("$.postulacionesNuevas").isNumber());
    }

    @Test
    void analizaElCvConIaYRegistraLaRevisionHumana() throws Exception {
        when(clienteIa.completar(any(), anyBoolean())).thenReturn(RESPUESTA_IA);
        when(clienteIa.modelo()).thenReturn("modelo-de-prueba");
        Usuario analista = analista();
        Usuario evaluador = evaluador();
        Long ofertaId = crearOferta(analista);
        publicar(analista, ofertaId, true, 200);
        Long postulacionId = postular(ofertaId, "ia-" + System.nanoTime() + "@correo.test");
        String cuerpo = json(Map.of("textoCv", TEXTO_CV));

        mvc.perform(como(analista, get("/ia/estado")))
                .andExpect(jsonPath("$.disponible").value(true))
                .andExpect(jsonPath("$.modelo").value("modelo-de-prueba"))
                .andExpect(jsonPath("$.uso.nivel").value("NORMAL"));
        mvc.perform(como(analista, post("/postulaciones/" + postulacionId + "/analisis-ia/vista-previa"))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(jsonPath("$.textoEnviado").value(not(org.hamcrest.Matchers.containsString("valentina@correo.test"))));
        mvc.perform(como(analista, post("/postulaciones/" + postulacionId + "/analisis-ia"))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("textoCv", ""))))
                .andExpect(status().isBadRequest());
        mvc.perform(como(analista, post("/postulaciones/" + postulacionId + "/analisis-ia"))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultado.puntaje").value(70))
                .andExpect(jsonPath("$.modelo").value("modelo-de-prueba"))
                .andExpect(jsonPath("$.id").doesNotExist());
        mvc.perform(como(evaluador, post("/postulaciones/" + postulacionId + "/analisis-ia"))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isForbidden());

        // En una solicitud: analista y evaluador asignado
        Number solicitudId = leer(mvc.perform(como(analista, post("/postulaciones/" + postulacionId + "/solicitud"))
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("responsableId", evaluador.getId())))).andReturn(), "$.id");
        mvc.perform(como(evaluador, post("/solicitudes/" + solicitudId + "/analisis-ia/vista-previa"))
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo)).andExpect(status().isOk());
        mvc.perform(como(evaluador, post("/solicitudes/" + solicitudId + "/analisis-ia"))
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo)).andExpect(status().isOk());
        mvc.perform(como(evaluador(), post("/solicitudes/" + solicitudId + "/analisis-ia"))
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo)).andExpect(status().isForbidden());

        // Asistente
        when(clienteIa.completar(any(), org.mockito.ArgumentMatchers.eq(false))).thenReturn("Tienes 1 postulacion por revisar.");
        mvc.perform(como(analista, post("/asistente/mensajes")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("mensajes", List.of(Map.of("rol", "usuario", "texto", "¿Qué tengo pendiente?"))))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.respuesta").value("Tienes 1 postulacion por revisar."));
        mvc.perform(como(analista, post("/asistente/mensajes")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("mensajes", List.of(Map.of("rol", "otro", "texto", "hola"))))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cierraOfertasYElPortalFiltraPorUbicacionYFechaDeCierre() throws Exception {
        Usuario analista = analista();
        Long ofertaId = crearOferta(analista);
        // Un borrador no se cierra
        mvc.perform(como(analista, patch("/ofertas/" + ofertaId + "/cierre")).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("motivo", "SIN_CUPOS")))).andExpect(status().isConflict());
        publicar(analista, ofertaId, true, 200);

        String ubicacion = "Calbuco-" + System.nanoTime();
        Map<String, Object> datos = new java.util.HashMap<>(oferta("Operador Sala Control", "Técnico B C"));
        datos.put("ubicacion", ubicacion);
        datos.put("fechaCierre", java.time.LocalDate.now().plusDays(5).toString());
        mvc.perform(como(analista, put("/ofertas/" + ofertaId)).contentType(MediaType.APPLICATION_JSON).content(json(datos)))
                .andExpect(jsonPath("$.fechaCierre").value(java.time.LocalDate.now().plusDays(5).toString()));
        datos.put("fechaCierre", "2020-01-01");
        mvc.perform(como(analista, put("/ofertas/" + ofertaId)).contentType(MediaType.APPLICATION_JSON).content(json(datos)))
                .andExpect(status().isBadRequest());

        mvc.perform(get("/public/ofertas").param("ubicacion", ubicacion.toLowerCase()))
                .andExpect(jsonPath("$[*].id", hasItem(ofertaId.intValue())));
        mvc.perform(get("/public/ofertas").param("ubicacion", "Punta Arenas inexistente"))
                .andExpect(jsonPath("$[*].id", org.hamcrest.Matchers.not(hasItem(ofertaId.intValue()))));

        // Cerrar por falta de cupos: sale del portal y no se puede volver a publicar
        mvc.perform(como(analista, patch("/ofertas/" + ofertaId + "/cierre")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("motivo", "SIN_CUPOS", "comentario", "Se completaron las 2 vacantes"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CERRADA"))
                .andExpect(jsonPath("$.motivoCierreEtiqueta").value("Se completaron los cupos"))
                .andExpect(jsonPath("$.cerradaEn").exists());
        mvc.perform(get("/public/ofertas/" + ofertaId)).andExpect(status().isNotFound());
        publicar(analista, ofertaId, true, 409);
        mvc.perform(como(analista, patch("/ofertas/" + ofertaId + "/cierre")).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("motivo", "DECISION_ADMINISTRATIVA")))).andExpect(status().isConflict());
        mvc.perform(como(analista, patch("/ofertas/" + ofertaId + "/cierre")).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of()))).andExpect(status().isBadRequest());
    }
}
