package com.duoc.aquachile_backend.common;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Datos generales de la documentacion Swagger (http://localhost:8080/swagger-ui.html).
 * Los endpoints se documentan solos a partir de los controladores; aqui se agrega el titulo
 * y el inicio de sesion con JWT para poder probarlos desde el navegador.
 */
@Configuration
public class OpenApiConfig {

    public static final String ESQUEMA_JWT = "jwt";

    @Bean
    public OpenAPI documentacionAquaChile() {
        return new OpenAPI()
                .info(new Info()
                        .title("API AquaChile - Evaluaciones psicolaborales")
                        .version("1.0")
                        .description("""
                                Backend del sistema de solicitudes de evaluación psicolaboral (DSY1104, Duoc UC).

                                Cómo probar los endpoints protegidos:
                                1. Ejecuta POST /auth/login (sección Autenticación) con un usuario de prueba,
                                   por ejemplo analista@aquachile.test.
                                2. Copia el valor de "token" de la respuesta.
                                3. Presiona el botón Authorize (arriba a la derecha), pega el token y confirma.

                                Los endpoints sin candado son públicos (portal de empleos, login y recuperación de contraseña).
                                Usa solo datos ficticios.""")
                        .contact(new Contact().name("Equipo AquaChile - DSY1104")))
                .addSecurityItem(new SecurityRequirement().addList(ESQUEMA_JWT))
                .components(new Components().addSecuritySchemes(ESQUEMA_JWT, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("Token que entrega POST /auth/login (vigente por 8 horas)")));
    }
}
