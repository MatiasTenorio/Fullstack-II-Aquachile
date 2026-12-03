# Pruebas y cobertura

El proyecto exige al menos **85 % de cobertura en el backend y en el frontend por separado**. Ambos lo cumplen y cada uno tiene una regla que falla si la cobertura baja de ese mínimo.

| Capa | Herramientas | Pruebas | Cobertura de líneas |
|---|---|---|---|
| Backend (Spring Boot) | JUnit 5, Spring Boot Test, MockMvc, Mockito, AssertJ, JaCoCo | 78 | 94,0 % |
| Frontend (React) | Vitest, React Testing Library, user-event, cobertura V8 | 174 | 92,0 % |

Medición del 30-11-2026.

## Backend

### Cómo correrlas

Las pruebas de integración usan la base PostgreSQL de desarrollo, así que primero hay que encenderla:

```
cd "C:\Users\Rodrigo\Documents\DUOC\Fullstack II\Fullstack-II-Aquachile"
docker compose up -d
cd aquachile-backend
.\mvnw verify
```

- `.\mvnw test` corre las pruebas y genera el reporte en `aquachile-backend\target\site\jacoco\index.html`.
- `.\mvnw verify` hace lo mismo y además falla si la cobertura de líneas baja de 85 %.
- Si la base está en otro puerto (por ejemplo 5433 en un computador de Duoc), antes de correrlas ejecuta: `$env:DB_URL = "jdbc:postgresql://localhost:5433/aquachile_db"`.

Cada prueba corre dentro de una transacción que se deshace al terminar, así que **no deja datos** en la base. Las pruebas crean sus propios usuarios y candidatos ficticios y no dependen de lo que ya exista. El correo y la IA se reemplazan por dobles de prueba: no se envían correos ni se llama a Groq.

### Qué se prueba

| Clase de prueba | Tipo | Qué cubre |
|---|---|---|
| `integracion/AutenticacionYUsuariosTest` | Integración (API completa) | Inicio de sesión, permisos por rol, cuentas, roles y activación, historial de acciones, contraseña con código por correo (vigencia, un solo uso, bloqueo tras 5 intentos) y cambio por el administrador |
| `integracion/SolicitudesTest` | Integración | Candidatos, creación de solicitudes con CV (validación de formato y contenido), filtros, acceso del evaluador solo a lo suyo, cambio de evaluador, entrevistas (cruce de horarios, reprogramación, realizada), pausa, reanudación, cancelación, informe y finalización, calendario y dashboard de cada rol |
| `integracion/OfertasYPostulacionesTest` | Integración | Ofertas (validaciones, publicar/retirar, eliminar), portal público, postulación con CV, duplicados, crear solicitud desde la postulación, descartar y reabrir, análisis de CV con IA y revisión humana, asistente |
| `integracion/GoogleCalendarTest` | Integración con un servidor local que imita a Google | Conexión de la cuenta (y sus errores), creación, actualización y borrado de eventos, renovación del permiso, permiso revocado y desconexión; entrevistas borradas o movidas desde Google (se cancelan o reprograman; horas inválidas se corrigen en Google) y feriados |
| `ia/AnonimizadorTest` | Unitaria | Que el texto enviado a la IA no lleve nombre, correo, teléfono, RUT, enlaces ni datos personales, y que conserve lo útil |
| `ia/AnalisisCvServiceTest` | Unitaria con Mockito | Puntaje ponderado calculado por el sistema, respuestas inválidas de la IA, permisos y estado con el uso diario |
| `ia/AsistenteServiceTest` | Unitaria con Mockito | Contexto de cada rol sin nombres de candidatos |
| `ia/ClienteGroqTest` | Unitaria con servidor HTTP local | Llamada a Groq y traducción de sus errores (clave, permisos, modelo, límite por minuto y diario), registro del uso que informa Groq |
| `ia/UsoIaTest` | Unitaria con reloj controlado | Niveles del aviso (normal, alto desde 80 %, agotado), hora en que vuelve y reinicio diario |
| `notificaciones/NotificacionesSolicitudTest` | Unitaria | Correos al crear una solicitud y al asignar evaluador |
| `correo/CorreoBrevoTest` | Unitaria con servidor HTTP local | Envío de correos por la API de Brevo (usado en Render) y sus errores |

### Cobertura por paquete

| Paquete | Líneas cubiertas | Cobertura |
|---|---|---|
| `auditoria` | 88 / 88 | 100,0 % |
| `auth` (todo) | 229 / 231 | 99,1 % |
| `candidatos` | 89 / 90 | 98,9 % |
| `entrevista` | 147 / 147 | 100,0 % |
| `googlecalendar` | 316 / 336 | 94,0 % |
| `ia` | 457 / 464 | 98,5 % |
| `notificaciones` | 48 / 52 | 92,3 % |
| `ofertas` | 107 / 107 | 100,0 % |
| `postulaciones` | 112 / 115 | 97,4 % |
| `solicitud` | 287 / 288 | 99,7 % |
| `common` | 25 / 32 | 78,1 % |
| `drive` | 77 / 153 | 50,3 % |

Lo principal sin cubrir es `drive/GoogleDriveAlmacen`, que guarda archivos en Google Drive real. En pruebas se usa el almacenamiento local, que es intercambiable con Drive.

## Frontend

### Cómo correrlas

```
cd "C:\Users\Rodrigo\Documents\DUOC\Fullstack II\Fullstack-II-Aquachile\aquachile-frontend"
npm run coverage
```

El resultado aparece en la consola y el reporte detallado en `aquachile-frontend\coverage\index.html`. Si la cobertura baja de 85 % en líneas, sentencias o funciones (o de 75 % en ramas), el comando falla. `npm test` corre las pruebas en modo observación mientras se programa.

No se cuentan `main.jsx` (solo monta la aplicación) ni dos archivos de datos de ejemplo del primer prototipo que ya no se usan.

### Qué se prueba

Cada pantalla tiene su archivo `.test.jsx` al lado: login, recuperación de contraseña, dashboard, solicitudes (lista, detalle y formulario), candidatos, calendario, usuarios, historial de acciones, ofertas, postulaciones, portal público y postulación, análisis de CV con IA y asistente. También se prueban el cliente de la API (`services/api.test.js`), la sesión (`context/AuthContext.test.jsx`), el menú por rol (`layouts/MainLayout.test.jsx`), las rutas (`App.test.jsx`), la vista previa del CV y la lectura del texto de PDF y DOCX.

Las llamadas al backend se reemplazan por respuestas de prueba, así que el frontend se prueba sin necesidad de tener el backend encendido.
