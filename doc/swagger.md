# Documentación de la API (Swagger)

El backend genera automáticamente la documentación de todos sus endpoints con **springdoc-openapi** (Swagger UI).

## Cómo abrirla

1. Inicia el backend (`.\mvnw spring-boot:run` en la carpeta `aquachile-backend`).
2. Abre en el navegador: <http://localhost:8080/swagger-ui.html>

La definición en formato OpenAPI (JSON) está en <http://localhost:8080/v3/api-docs>.

## Cómo probar un endpoint protegido

1. Abre la sección **Autenticación** → `POST /auth/login` → **Try it out**.
2. Escribe un usuario de prueba y presiona **Execute**:
   ```json
   { "email": "analista@aquachile.test", "password": "Aqua2026!" }
   ```
3. Copia el valor de `token` de la respuesta (sin comillas).
4. Presiona **Authorize** (arriba a la derecha), pega el token y presiona **Authorize** → **Close**.
5. Ahora cualquier endpoint se puede probar con **Try it out**. El token queda guardado aunque recargues la página.

Los endpoints sin candado son públicos: portal de empleos (`/public/ofertas`), login y recuperación de contraseña.

## Organización

Los endpoints están agrupados por tema: Autenticación, Contraseña, Usuarios, Candidatos, Dashboard, Solicitudes, CV de solicitudes, Informes, Entrevistas, Calendario, Google Calendar, Google Drive, Ofertas, Postulaciones, Portal público e Inteligencia artificial.

La documentación es pública, pero solo describe la API: cada endpoint sigue pidiendo su token y su rol.
