package com.duoc.aquachile_backend.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.duoc.aquachile_backend.auth.Rol;
import com.duoc.aquachile_backend.auth.Usuario;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/** Inicio de sesion, permisos por rol, administracion de cuentas y contrasenas con codigo por correo. */
class AutenticacionYUsuariosTest extends PruebaIntegracion {

    private static final Pattern CODIGO = Pattern.compile("\\b(\\d{6})\\b");

    private String ultimoCodigoEnviado(String para) {
        ArgumentCaptor<String> texto = ArgumentCaptor.forClass(String.class);
        verify(correo, org.mockito.Mockito.atLeastOnce()).enviar(eq(para), anyString(), texto.capture());
        Matcher m = CODIGO.matcher(texto.getValue());
        assertThat(m.find()).isTrue();
        return m.group(1);
    }

    @Test
    void iniciaSesionYConsultaSusDatos() throws Exception {
        Usuario analista = analista();

        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", analista.getEmail(), "password", CLAVE))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.usuario.rol").value("ANALISTA_RECLUTAMIENTO"));
        mvc.perform(como(analista, get("/auth/me")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(analista.getEmail()));
    }

    @Test
    void rechazaClaveIncorrectaCuentaInactivaYDatosInvalidos() throws Exception {
        Usuario analista = analista();
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", analista.getEmail(), "password", "otra-clave"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").value("Credenciales invalidas"));

        Usuario inactivo = evaluador();
        inactivo.setActivo(false);
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", inactivo.getEmail(), "password", CLAVE))))
                .andExpect(status().isUnauthorized());

        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"no-es-correo\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.email").exists());
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content("{esto no es json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El cuerpo de la peticion no es un JSON valido"));
    }

    @Test
    void sinTokenOConElRolEquivocadoNoHayAcceso() throws Exception {
        mvc.perform(get("/solicitudes")).andExpect(status().isUnauthorized());
        mvc.perform(get("/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer token-falso")).andExpect(status().isUnauthorized());

        Usuario evaluador = evaluador();
        mvc.perform(como(evaluador, get("/usuarios"))).andExpect(status().isForbidden());
        mvc.perform(como(evaluador, get("/candidatos"))).andExpect(status().isForbidden());
    }

    @Test
    void elAdministradorCreaCuentasYCambiaRolYEstado() throws Exception {
        Usuario admin = administrador();

        Number id = leer(mvc.perform(como(admin, post("/usuarios")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nombre", "  Nueva Analista ", "email", "Nueva.Analista@AquaChile.cl",
                                "rol", "ANALISTA_RECLUTAMIENTO"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Nueva Analista"))
                .andExpect(jsonPath("$.email").value("nueva.analista@aquachile.cl"))
                .andReturn(), "$.id");

        mvc.perform(como(admin, post("/usuarios")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nombre", "Otra", "email", "nueva.analista@aquachile.cl", "rol", "ADMINISTRADOR"))))
                .andExpect(status().isConflict());
        mvc.perform(como(admin, post("/usuarios")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nombre", "", "email", "x"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.nombre").value("El nombre es obligatorio"));

        mvc.perform(como(admin, patch("/usuarios/" + id)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("rol", "PROFESIONAL_EVALUADOR", "activo", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("PROFESIONAL_EVALUADOR"))
                .andExpect(jsonPath("$.activo").value(false));
        mvc.perform(como(admin, patch("/usuarios/" + id)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("activo", true))))
                .andExpect(jsonPath("$.activo").value(true));
        mvc.perform(como(admin, patch("/usuarios/" + admin.getId())).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("activo", false))))
                .andExpect(status().isConflict());
        mvc.perform(como(admin, patch("/usuarios/999999999")).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNotFound());

        mvc.perform(como(admin, get("/usuarios")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].email", hasItem("nueva.analista@aquachile.cl")));
        mvc.perform(como(admin, get("/usuarios/" + admin.getId() + "/acciones")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.acciones[*].tipo", hasItem("USUARIO_CREADO")))
                .andExpect(jsonPath("$.acciones[*].tipo", hasItem("ROL_CAMBIADO")))
                .andExpect(jsonPath("$.acciones[*].tipo", hasItem("USUARIO_DESACTIVADO")));
        mvc.perform(como(admin, get("/usuarios/" + admin.getId() + "/acciones").param("categoria", "CUENTA").param("pagina", "-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.acciones[*].tipo", hasItem("SESION_INICIADA")))
                .andExpect(jsonPath("$.pagina").value(0));
        mvc.perform(como(admin, get("/usuarios/999999999/acciones"))).andExpect(status().isNotFound());
        mvc.perform(como(admin, get("/usuarios/1/acciones").param("categoria", "NO_EXISTE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("Valor invalido para el parametro 'categoria'"));
    }

    @Test
    void elAnalistaVeLosEvaluadoresActivos() throws Exception {
        Usuario analista = analista();
        Usuario evaluador = crearUsuario(Rol.PROFESIONAL_EVALUADOR, "Evaluadora Activa Prueba");

        mvc.perform(como(analista, get("/usuarios/evaluadores")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(evaluador.getId().intValue())));
    }

    @Test
    void defineSuContrasenaConElCodigoEnviadoAlCorreo() throws Exception {
        Usuario usuario = evaluador();

        mvc.perform(post("/auth/password/codigo").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", usuario.getEmail().toUpperCase()))))
                .andExpect(status().isOk());
        String codigo = ultimoCodigoEnviado(usuario.getEmail());

        // Un segundo pedido antes de un minuto no genera otro codigo
        mvc.perform(post("/auth/password/codigo").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("email", usuario.getEmail())))).andExpect(status().isOk());
        verify(correo, org.mockito.Mockito.times(1)).enviar(eq(usuario.getEmail()), anyString(), anyString());

        mvc.perform(post("/auth/password/restablecer").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", usuario.getEmail(), "codigo", "000000x", "nuevaPassword", "NuevaClave1"))))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/auth/password/restablecer").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", usuario.getEmail(), "codigo", codigo, "nuevaPassword", "corta"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.nuevaPassword").exists());
        mvc.perform(post("/auth/password/restablecer").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", usuario.getEmail(), "codigo", codigo, "nuevaPassword", "NuevaClave1"))))
                .andExpect(status().isOk());
        // El codigo sirve una sola vez
        mvc.perform(post("/auth/password/restablecer").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", usuario.getEmail(), "codigo", codigo, "nuevaPassword", "OtraClave2"))))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", usuario.getEmail(), "password", "NuevaClave1"))))
                .andExpect(status().isOk());
    }

    @Test
    void unCorreoDesconocidoRecibeLaMismaRespuestaSinEnviarNada() throws Exception {
        mvc.perform(post("/auth/password/codigo").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", "nadie-" + System.nanoTime() + "@aquachile.cl"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensaje").exists());
        mvc.perform(post("/auth/password/restablecer").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", "nadie@aquachile.cl", "codigo", "123456", "nuevaPassword", "NuevaClave1"))))
                .andExpect(status().isBadRequest());
        verify(correo, never()).enviar(anyString(), anyString(), anyString());
    }

    @Test
    void elCodigoSeBloqueaDespuesDeCincoIntentosYUnFalloDeCorreoNoRompeLaRespuesta() throws Exception {
        Usuario usuario = analista();
        doThrow(new IllegalStateException("SMTP caido")).when(correo).enviar(eq(usuario.getEmail()), anyString(), anyString());
        mvc.perform(post("/auth/password/codigo").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("email", usuario.getEmail())))).andExpect(status().isOk());
        String codigo = ultimoCodigoEnviado(usuario.getEmail());

        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/auth/password/restablecer").contentType(MediaType.APPLICATION_JSON)
                            .content(json(Map.of("email", usuario.getEmail(), "codigo", "999999", "nuevaPassword", "NuevaClave1"))))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(post("/auth/password/restablecer").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", usuario.getEmail(), "codigo", codigo, "nuevaPassword", "NuevaClave1"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void elAdministradorCambiaLaContrasenaDeOtraCuentaConUnCodigo() throws Exception {
        Usuario admin = administrador();
        Usuario objetivo = evaluador();
        Usuario otroAdmin = administrador();

        mvc.perform(como(admin, post("/usuarios/" + otroAdmin.getId() + "/password/codigo")))
                .andExpect(status().isForbidden());
        mvc.perform(como(admin, post("/usuarios/999999999/password/codigo"))).andExpect(status().isNotFound());

        mvc.perform(como(admin, post("/usuarios/" + objetivo.getId() + "/password/codigo")))
                .andExpect(status().isOk());
        String codigo = ultimoCodigoEnviado(admin.getEmail());
        mvc.perform(como(admin, post("/usuarios/" + objetivo.getId() + "/password/codigo")))
                .andExpect(status().isTooManyRequests());

        mvc.perform(como(admin, post("/usuarios/" + objetivo.getId() + "/password")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("codigo", "111111", "nuevaPassword", "ClaveAdmin9"))))
                .andExpect(status().isBadRequest());
        mvc.perform(como(admin, post("/usuarios/" + objetivo.getId() + "/password")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("codigo", codigo, "nuevaPassword", "ClaveAdmin9"))))
                .andExpect(status().isOk());
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", objetivo.getEmail(), "password", "ClaveAdmin9"))))
                .andExpect(status().isOk());
    }

    @Test
    void siElCorreoDelAdministradorFallaAvisaQueNoSePudoEnviar() throws Exception {
        Usuario admin = administrador();
        Usuario objetivo = analista();
        doThrow(new IllegalStateException("SMTP caido")).when(correo).enviar(eq(admin.getEmail()), anyString(), anyString());

        mvc.perform(como(admin, post("/usuarios/" + objetivo.getId() + "/password/codigo")))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void elAccesoInternoEsSoloParaElDominioCorporativo() throws Exception {
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", "persona@gmail.com", "password", CLAVE))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").value("El acceso interno es solo para cuentas corporativas @aquachile.cl"));
        mvc.perform(como(administrador(), post("/usuarios")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nombre", "Externa", "email", "externa@gmail.com", "rol", "ANALISTA_RECLUTAMIENTO"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void elAdministradorVeElRegistroDeCorreos() throws Exception {
        Usuario usuario = analista();
        mvc.perform(post("/auth/password/codigo").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("email", usuario.getEmail())))).andExpect(status().isOk());

        mvc.perform(como(administrador(), get("/correos")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].destinatario", org.hamcrest.Matchers.hasItem(usuario.getEmail())))
                .andExpect(jsonPath("$[0].tipoEtiqueta").exists());
        mvc.perform(como(usuario, get("/correos"))).andExpect(status().isForbidden());
    }

    @Test
    void elAccesoCorporativoSimuladoEntregaUnCodigoDeUnSoloUso() throws Exception {
        Usuario usuario = analista();
        String codigo = leer(mvc.perform(post("/auth/entra-simulado/autorizar").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", usuario.getEmail(), "password", CLAVE))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proveedor").value("Microsoft Entra ID (simulado)"))
                .andReturn(), "$.codigo");

        mvc.perform(post("/auth/entra-simulado/token").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("codigo", codigo))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").exists())
                .andExpect(jsonPath("$.usuario.email").value(usuario.getEmail()));
        // El codigo sirve una sola vez, y no sirve un token de sesion ni un texto cualquiera
        mvc.perform(post("/auth/entra-simulado/token").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("codigo", codigo)))).andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/entra-simulado/token").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("codigo", token(usuario).substring(7))))).andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/entra-simulado/token").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("codigo", "no-es-un-codigo")))).andExpect(status().isUnauthorized());
        // Cuentas externas o claves incorrectas no reciben codigo
        mvc.perform(post("/auth/entra-simulado/autorizar").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("email", "x@gmail.com", "password", CLAVE)))).andExpect(status().isForbidden());
        mvc.perform(post("/auth/entra-simulado/autorizar").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("email", usuario.getEmail(), "password", "mala")))).andExpect(status().isUnauthorized());
    }
}
