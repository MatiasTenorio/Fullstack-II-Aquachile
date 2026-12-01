package com.duoc.aquachile_backend.integracion;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.duoc.aquachile_backend.auth.Rol;
import com.duoc.aquachile_backend.auth.Usuario;
import com.duoc.aquachile_backend.auth.UsuarioRepository;
import com.duoc.aquachile_backend.correo.EnviadorCorreo;
import com.duoc.aquachile_backend.ia.ClienteIa;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/**
 * Base de las pruebas de integracion: levanta la aplicacion completa (seguridad, controladores,
 * servicios y repositorios) contra la base PostgreSQL configurada en DB_URL y recorre la API con
 * MockMvc, igual que lo haria el frontend.
 *
 * Cada prueba corre dentro de una transaccion que se deshace al terminar, asi que no deja datos.
 * Por lo mismo, las pruebas crean sus propios usuarios y candidatos y no suponen que la base este vacia.
 * El correo y la IA se reemplazan por dobles de prueba: no se envian correos reales ni se llama a Groq.
 */
@SpringBootTest(properties = {
        "app.mail.enabled=false",
        "app.drive.enabled=false",
        "app.google.calendar.enabled=false",
        "app.ia.enabled=true",
        "app.ia.api-key=clave-de-prueba",
        "app.ia.modelo=modelo-de-prueba",
        "app.storage.local-path=${java.io.tmpdir}/aquachile-pruebas"
})
@AutoConfigureMockMvc
@Transactional
public abstract class PruebaIntegracion {

    protected static final String CLAVE = "Clave2026!";

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected UsuarioRepository usuarioRepository;

    @Autowired
    protected PasswordEncoder passwordEncoder;

    @Autowired
    protected ObjectMapper json;

    @MockitoBean
    protected EnviadorCorreo correo;

    @MockitoBean
    protected ClienteIa clienteIa;

    private final Map<Long, String> tokens = new HashMap<>();

    @BeforeEach
    void limpiarTokens() {
        tokens.clear();
    }

    /** Crea una cuenta con la clave CLAVE y un correo unico. */
    protected Usuario crearUsuario(Rol rol, String nombre) {
        Usuario usuario = new Usuario();
        usuario.setNombre(nombre);
        usuario.setEmail("prueba-" + UUID.randomUUID() + "@aquachile.test");
        usuario.setRol(rol);
        usuario.setPasswordHash(passwordEncoder.encode(CLAVE));
        return usuarioRepository.save(usuario);
    }

    protected Usuario analista() {
        return crearUsuario(Rol.ANALISTA_RECLUTAMIENTO, "Analista de Prueba");
    }

    protected Usuario evaluador() {
        return crearUsuario(Rol.PROFESIONAL_EVALUADOR, "Evaluador de Prueba");
    }

    protected Usuario administrador() {
        return crearUsuario(Rol.ADMINISTRADOR, "Administrador de Prueba");
    }

    /** Inicia sesion por la API (POST /auth/login) y guarda el token para las siguientes peticiones. */
    protected String token(Usuario usuario) throws Exception {
        String guardado = tokens.get(usuario.getId());
        if (guardado != null) {
            return guardado;
        }
        MvcResult respuesta = mvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", usuario.getEmail(), "password", CLAVE))))
                .andExpect(status().isOk())
                .andReturn();
        String token = "Bearer " + leer(respuesta, "$.token");
        tokens.put(usuario.getId(), token);
        return token;
    }

    /** Agrega el token del usuario a la peticion. */
    protected <B extends AbstractMockHttpServletRequestBuilder<B>> B como(Usuario usuario, B peticion) throws Exception {
        return peticion.header(HttpHeaders.AUTHORIZATION, token(usuario));
    }

    protected String json(Object objeto) {
        return json.writeValueAsString(objeto);
    }

    @SuppressWarnings("unchecked")
    protected <T> T leer(MvcResult respuesta, String ruta) throws Exception {
        return (T) JsonPath.read(respuesta.getResponse().getContentAsString(StandardCharsets.UTF_8), ruta);
    }

    protected Long leerId(MvcResult respuesta) throws Exception {
        Number id = leer(respuesta, "$.id");
        return id.longValue();
    }

    /** PDF minimo valido para las validaciones del sistema (empieza con %PDF). */
    protected static byte[] pdf(String texto) {
        return ("%PDF-1.4\n% " + texto + "\n%%EOF").getBytes(StandardCharsets.ISO_8859_1);
    }

    protected static MockMultipartFile archivoPdf(String campo, String nombre) {
        return new MockMultipartFile(campo, nombre, "application/pdf", pdf(nombre));
    }

    /** Crea un candidato por la API y devuelve su id. */
    protected Long crearCandidato(Usuario analista, String nombre) throws Exception {
        MvcResult respuesta = mvc.perform(como(analista, post("/candidatos"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nombre", nombre,
                                "correo", "candidato-" + UUID.randomUUID() + "@correo.test",
                                "telefono", "+56 9 1234 5678"))))
                .andExpect(status().isCreated())
                .andReturn();
        return leerId(respuesta);
    }

    /** Crea una solicitud con CV por la API (como lo hace la pantalla Nueva solicitud) y devuelve su id. */
    protected Long crearSolicitud(Usuario analista, Usuario evaluador) throws Exception {
        Long candidatoId = crearCandidato(analista, "Camila Rojas Prueba");
        MvcResult respuesta = mvc.perform(como(analista, multipart("/solicitudes")
                        .file(archivoPdf("cv", "cv-camila.pdf"))
                        .param("candidatoId", candidatoId.toString())
                        .param("responsableId", evaluador.getId().toString())
                        .param("familiaCargo", "Técnico B C")
                        .param("cargo", "Operador Sala Control")))
                .andExpect(status().isCreated())
                .andReturn();
        return leerId(respuesta);
    }
}
