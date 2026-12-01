# Despliegue en la nube (Render + Neon)

| Pieza | Dónde | Plan | Dirección |
|---|---|---|---|
| Frontend (React) | Render, sitio estático | Gratis | `https://aquachile-duoc-web.onrender.com` |
| Backend (Spring Boot, Docker) | Render, web service | Gratis | `https://aquachile-duoc-api.onrender.com` |
| Base de datos (PostgreSQL) | Neon | Gratis, sin vencimiento | (privada) |
| Archivos (CV e informes) | Google Drive | (la cuenta que ya usan) | |
| Correo | Brevo (API HTTP) | Gratis, 300 correos al día | |
| IA | Groq | (la clave que ya tienen) | |

La configuración de Render está en `render.yaml`, en la raíz del repositorio. Render la lee y crea los dos servicios de una vez.

**Por qué estas decisiones:**
- **Correo por Brevo y no por Gmail SMTP:** el plan gratuito de Render bloquea los puertos SMTP (25, 465 y 587), así que los códigos y avisos no saldrían. Brevo envía por HTTPS. En local se sigue usando Gmail SMTP.
- **Archivos en Google Drive:** el disco de Render se borra en cada reinicio o despliegue; los CV se perderían.
- **Base en Neon y no en Render:** la base gratuita de Render se borra a los 30 días. La de Neon no vence.

**Antes de empezar:** el código con estos cambios debe estar en la rama `main` de GitHub (`MatiasTenorio/Fullstack-II-Aquachile`), porque Render despliega desde ahí. Ustedes trabajan en `develop`: hagan commit y push de los cambios en `develop` y luego únanlos a `main` (por ejemplo, con un Pull Request de `develop` a `main` en GitHub). Ten a mano tu archivo `aquachile-backend\src\main\resources\application-local.properties`: de ahí salen las claves de Google y Groq.

---

## Paso 1. Base de datos en Neon

1. Entra a <https://console.neon.tech> y crea una cuenta (puedes usar tu cuenta de GitHub).
2. Crea un proyecto:
   - **Project name:** `aquachile`
   - **Postgres version:** la que venga por defecto
   - **Region:** **AWS US East 1 (N. Virginia)** (la más cercana al backend en Render)
3. En el panel del proyecto presiona **Connect**. En la ventana:
   - Desactiva **Connection pooling** (Flyway necesita una conexión directa).
   - Verás una dirección parecida a esta:
     ```
     postgresql://neondb_owner:npg_AbCd1234@ep-cool-name-123456.us-east-1.aws.neon.tech/neondb?sslmode=require&channel_binding=require
     ```
4. De esa dirección saca tres datos (Java no acepta la dirección completa):
   - **DB_URL:** `jdbc:postgresql://` + lo que va entre `@` y `?` + `?sslmode=require`. Con el ejemplo:
     `jdbc:postgresql://ep-cool-name-123456.us-east-1.aws.neon.tech/neondb?sslmode=require`
   - **DB_USER:** lo que va entre `//` y `:` (en el ejemplo `neondb_owner`)
   - **DB_PASSWORD:** lo que va entre `:` y `@` (en el ejemplo `npg_AbCd1234`)

No hace falta crear tablas: al iniciar, el backend aplica todas las migraciones (V1 a V15), con los usuarios de prueba y las ofertas de ejemplo.

## Paso 2. Correo en Brevo

1. Crea una cuenta en <https://www.brevo.com> (plan gratuito).
2. **Verifica el remitente:** menú de tu cuenta → **Senders, Domains & Dedicated IPs** → **Senders** → **Add a sender**. Usa el Gmail desde el que quieres enviar (por ejemplo `mtvj2701@gmail.com`) y confirma con el correo que te llega.
3. **Crea la clave de la API:** menú de tu cuenta → **SMTP & API** → pestaña **API Keys** → **Generate a new API key**. Copia la clave (empieza con `xkeysib-`). Solo se muestra una vez.

Si los correos llegan a spam, márcalos como "No es spam" la primera vez: pasa porque el remitente es una dirección de Gmail enviada desde otro servidor.

## Paso 3. Google Cloud: dirección de regreso de Google Calendar

Para conectar Google Calendar desde la nube, Google tiene que aceptar la nueva dirección del backend.

1. Entra a <https://console.cloud.google.com> con la cuenta dueña del proyecto.
2. **Google Auth Platform** → **Clientes** → abre el cliente OAuth que usan.
3. En **URIs de redireccionamiento autorizados** presiona **Agregar URI** y escribe (sin borrar la de localhost):
   ```
   https://aquachile-duoc-api.onrender.com/google/calendar/callback
   ```
4. Guarda.

Google Drive no necesita cambios: el permiso guardado (refresh token) funciona desde cualquier servidor.

## Paso 4. Crear los servicios en Render

1. Entra a <https://dashboard.render.com> con tu cuenta de GitHub y autoriza el acceso al repositorio del proyecto.
2. **New** → **Blueprint** → elige el repositorio `Fullstack-II-Aquachile` y la rama `main`.
3. Render lee `render.yaml` y muestra los dos servicios: `aquachile-duoc-api` y `aquachile-duoc-web`. Pide los valores secretos. Complétalos así:

| Variable | Valor |
|---|---|
| `DB_URL` | El DB_URL que armaste en el paso 1 |
| `DB_USER` | El usuario de Neon |
| `DB_PASSWORD` | La contraseña de Neon |
| `GOOGLE_CLIENT_ID` | El valor de `app.drive.client-id` de tu `application-local.properties` |
| `GOOGLE_CLIENT_SECRET` | El valor de `app.drive.client-secret` |
| `GOOGLE_REFRESH_TOKEN` | El valor de `app.drive.refresh-token` |
| `BREVO_API_KEY` | La clave de Brevo del paso 2 |
| `MAIL_FROM` | El Gmail verificado en Brevo |
| `GROQ_API_KEY` | El valor de `app.ia.api-key` |

`JWT_SECRET` no se escribe: Render genera uno aleatorio.

4. Presiona **Deploy Blueprint**. El frontend tarda 1 a 2 minutos; el backend, la primera vez, entre 5 y 10 (descarga Maven y compila).

## Paso 5. Revisar las direcciones

Si el nombre de un servicio ya estaba ocupado en Render, la dirección cambia (por ejemplo, `aquachile-duoc-api-x7k2.onrender.com`). Compara las direcciones que muestra Render con las de la tabla del inicio. Si alguna es distinta:

1. En `aquachile-duoc-api` → **Environment**, corrige `CORS_ORIGINS`, `FRONTEND_URL` (dirección del frontend) y `GOOGLE_CALENDAR_REDIRECT_URI` (dirección del backend + `/google/calendar/callback`). Guarda: el backend se reinicia solo.
2. En `aquachile-duoc-web` → **Environment**, corrige `VITE_API_URL` (dirección del backend). Luego **Manual Deploy** → **Clear build cache & deploy**: esta variable se incorpora al compilar, así que hay que volver a compilar.
3. Repite el paso 3 con la dirección correcta.
4. Corrige también `render.yaml` en el repositorio, para que quede igual.

## Paso 6. Probar

1. **Backend:** abre `https://aquachile-duoc-api.onrender.com/actuator/health`. Debe responder `{"status":"UP"}`.
2. **Swagger:** `https://aquachile-duoc-api.onrender.com/swagger-ui.html`.
3. **Portal público:** `https://aquachile-duoc-web.onrender.com` abre las ofertas de empleo.
4. **Acceso interno:** inicia sesión con los usuarios de prueba (por ejemplo `analista@aquachile.test`, contraseña `Aqua2026!`).
5. **Correo:** desde "¿Olvidaste tu contraseña?" pide un código para una cuenta con correo real (las `.test` no reciben correos) y revisa que llegue.
6. **IA:** abre el asistente y haz una pregunta.

## Cosas a tener en cuenta

- **Arranque en frío:** el backend gratuito se duerme tras 15 minutos sin uso y tarda cerca de un minuto en despertar. Antes de una presentación, abre la dirección `/actuator/health` del backend un par de minutos antes.
- **Contraseñas públicas:** las cuentas de prueba (`*@aquachile.test`, contraseña `Aqua2026!`) vienen de una migración del repositorio, así que cualquiera que lea el código las conoce. Úsalas solo para la demostración y con datos ficticios. Después de la evaluación, desactívalas desde Usuarios o borra el proyecto en Neon.
- **Despliegues automáticos:** cada `git push` a `main` vuelve a desplegar el servicio cuyo código cambió.
- **Pruebas:** no corren en Render (necesitan PostgreSQL). Corren en GitHub Actions en cada push: `Backend CI` y `Frontend CI`, cada uno con su regla de 85 % de cobertura.
- **Solo datos ficticios:** el sitio es público. No subas CVs ni datos de personas reales.
