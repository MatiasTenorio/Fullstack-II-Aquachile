# AquaChile – Evaluaciones psicolaborales

Aplicación web para gestionar el proceso de evaluación psicolaboral de AquaChile, desde que se publica una oferta de trabajo hasta que el psicólogo entrega su informe.

Proyecto de la asignatura **DSY1104 – Desarrollo Full Stack II** (DuocUC). Todos los datos son ficticios.

**Versión en línea**

| Parte | Dirección |
| --- | --- |
| Aplicación | https://aquachile-duoc-web.onrender.com |
| API | https://aquachile-duoc-api.onrender.com |
| Documentación de la API (Swagger) | https://aquachile-duoc-api.onrender.com/swagger-ui.html |

> El plan gratuito de Render "duerme" el servidor cuando no se usa. La primera carga puede tardar cerca de un minuto.

---

## ¿Qué hace?

1. **La empresa publica ofertas** de trabajo en un portal público.
2. **Las personas postulan** desde el portal y adjuntan su CV. No necesitan cuenta.
3. **El analista revisa las postulaciones.** Puede pedir un análisis del CV con IA como apoyo y luego decide si crea una solicitud de evaluación.
4. **El evaluador agenda la entrevista.** Se copia sola a su Google Calendar.
5. **El evaluador sube el informe** y la solicitud queda finalizada.

Cada paso queda registrado: quién lo hizo y cuándo.

### Estados de una solicitud

```
Pendiente ──> En proceso ──> Finalizada
   (al agendar la entrevista)   (al subir el informe)
```

Una solicitud también se puede **pausar** (y luego reanudar) o **cancelar**.

### Roles

| Rol | Qué hace |
| --- | --- |
| Analista de Reclutamiento | Publica ofertas, revisa postulaciones, registra candidatos y crea solicitudes asignadas a un evaluador. |
| Profesional Evaluador | Ve solo sus solicitudes, agenda entrevistas y sube el informe. |
| Administrador | Crea cuentas, asigna roles, activa o desactiva usuarios y revisa el historial de acciones. |

---

## Funciones principales

- **Portal de empleos** público con ofertas y postulación con CV (PDF o Word).
- **Solicitudes de evaluación** con estados, historial de cambios y CV visible dentro de la app.
- **Calendario de entrevistas** sincronizado con **Google Calendar** en ambos sentidos: si se borra o mueve la entrevista en Google, también cambia en AquaChile. Muestra los feriados de Chile.
- **Inteligencia artificial (Groq):**
  - Análisis orientativo del CV. Antes de enviarlo se ocultan los datos personales y la persona ve exactamente qué se enviará. La IA no decide: la decisión siempre es humana.
  - Asistente que responde dudas sobre cómo usar el sistema.
  - Aviso cuando se está acabando el uso gratuito del día.
- **Correos automáticos** (Brevo) para códigos de acceso y avisos.
- **Archivos en Google Drive**: CV e informes.
- **Dashboard** con indicadores del proceso.
- **Historial de acciones** de cada usuario.
- **Seguridad:** inicio de sesión con token (JWT), permisos por rol y contraseñas definidas con un código enviado por correo.

---

## Tecnologías

| Parte | Tecnología |
| --- | --- |
| Frontend | React 19, Vite, Bootstrap 5, React Router |
| Backend | Java 21, Spring Boot 4, Spring Security (JWT) |
| Base de datos | PostgreSQL (Neon en la nube), migraciones con Flyway |
| Servicios externos | Groq (IA), Brevo (correo), Google Calendar y Google Drive |
| Documentación de la API | Swagger (springdoc-openapi) |
| Pruebas | JUnit 5, MockMvc y JaCoCo (backend) · Vitest y Testing Library (frontend) |
| Despliegue | Render (frontend y backend en Docker) + Neon (base de datos) |

---

## Estructura del repositorio

```
aquachile-backend/    API en Spring Boot
aquachile-frontend/   Aplicación web en React
docker-compose.yml    Base de datos local (PostgreSQL)
render.yaml           Configuración del despliegue en Render
```

---

## Cómo ejecutarlo en tu computador

### Necesitas

- Java 21
- Node.js 20.19 o superior
- Docker Desktop (para la base de datos)

### Pasos

**1. Levantar la base de datos**

```
docker compose up -d postgres
```

**2. Configurar las claves (solo la primera vez)**

Crea el archivo `aquachile-backend/src/main/resources/application-local.properties`. Este archivo **no se sube a Git** porque guarda claves privadas. Sin él la aplicación funciona igual, pero sin IA, correo ni Google:

| Para activar | Propiedades |
| --- | --- |
| IA | `app.ia.api-key` |
| Correo con Gmail | `app.mail.enabled=true`, `spring.mail.username`, `spring.mail.password` |
| Google Drive | `app.drive.enabled=true`, `app.drive.client-id`, `app.drive.client-secret`, `app.drive.refresh-token` |
| Google Calendar | `app.google.calendar.enabled=true` (usa el mismo cliente de Google que Drive) |

Sin correo configurado, los códigos de acceso aparecen en la consola del backend.

**3. Iniciar el backend**

```
cd aquachile-backend
.\mvnw spring-boot:run
```

Queda en http://localhost:8080. Al iniciar, Flyway crea o actualiza las tablas solo.

**4. Iniciar el frontend** (en otra terminal)

```
cd aquachile-frontend
npm install
npm run dev
```

Abre http://localhost:5173.

### Cuentas de prueba

| Rol | Correo |
| --- | --- |
| Analista | analista@aquachile.test |
| Evaluador | evaluador@aquachile.test |
| Administrador | admin@aquachile.test |

La contraseña de prueba la entrega el equipo. Son cuentas solo para la demostración: se desactivarán después de la evaluación.

---

## Pruebas

| Parte | Cantidad | Cobertura de líneas | Comando |
| --- | --- | --- | --- |
| Backend | 78 | 94 % | `.\mvnw verify` (en `aquachile-backend`) |
| Frontend | 174 | 92 % | `npm run coverage` (en `aquachile-frontend`) |

Ambos comandos fallan si la cobertura baja del mínimo exigido (85 %). Las pruebas del backend necesitan la base de datos local encendida.

Para correr una sola prueba:

```
.\mvnw test "-Dtest=GoogleCalendarTest"
npx vitest run src/pages/Calendario.test.jsx
```

---

## Documentación de la API

Con el backend encendido, abre `/swagger-ui.html`:

- Local: http://localhost:8080/swagger-ui.html
- En línea: https://aquachile-duoc-api.onrender.com/swagger-ui.html

Para probar los endpoints protegidos:

1. Inicia sesión con `POST /auth/login`.
2. Copia el `token` de la respuesta.
3. Pégalo en el botón **Authorize**.

---

## Despliegue

El archivo `render.yaml` crea en Render los dos servicios:

- el **frontend** como sitio estático;
- el **backend** con Docker.

La base de datos está en **Neon**. Cada cambio que se sube a la rama `develop` se publica automáticamente.

Las claves (base de datos, JWT, Groq, Brevo y Google) se cargan como variables de entorno en Render, nunca en el repositorio.

---

## Documentación del proyecto

La documentación detallada (despliegue paso a paso, IA, Google Calendar, pruebas y Swagger) y el registro de cambios están en la carpeta compartida del equipo en Google Drive.
