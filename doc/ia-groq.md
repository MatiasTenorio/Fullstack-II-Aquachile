# Asistente de IA con Groq

El sistema usa IA como **apoyo**, nunca para decidir. Tiene dos funciones:

1. **Análisis de CV** (en el detalle de una postulación o de una solicitud): resumen, fortalezas, brechas, preguntas sugeridas para la entrevista y un puntaje orientativo con criterios fijos y visibles (requisitos 40%, experiencia 30%, formación 15%, competencias 15%). El puntaje lo calcula el sistema con esos pesos, no la IA. El resultado **no se guarda** (se muestra solo en pantalla) y no cambia ningún estado: la decisión de crear la solicitud o descartar la postulación la toma siempre una persona. En el historial de acciones queda registrado quién generó un análisis y el puntaje orientativo.
2. **Asistente** (botón "Asistente" abajo a la derecha): explica cómo usar el sistema y responde qué tiene pendiente cada usuario.

Si la IA no está configurada, el sistema funciona igual: el botón del asistente no aparece y el análisis indica que no está activado.

## Qué datos salen hacia Groq

- **Análisis de CV:** solo el texto del CV, después de quitar nombre, correo, teléfono, RUT, enlaces y líneas como fecha de nacimiento, edad, estado civil, nacionalidad o dirección. Antes de enviar, la pantalla muestra el texto exacto y la persona debe confirmar. El archivo del CV nunca sale del sistema.
- **Asistente:** la pregunta y un resumen de los datos del usuario: números de solicitud, cargos, estados, fechas y nombres de los usuarios internos. **No** se envían nombres de candidatos ni CVs.
- Igual es un servicio externo: **usar solo CVs ficticios o de prueba.**

## Parte 1: crear la clave en Groq (se hace una sola vez)

1. Entra a <https://console.groq.com> y crea una cuenta (puede ser con Google).
2. Menú **API Keys** → **Create API Key**. Ponle un nombre (por ejemplo `aquachile-local`) y copia la clave que empieza con `gsk_`. Solo se muestra una vez.
3. Recomendado: en **Settings → Data Controls** activa **Zero Data Retention**, para que Groq no guarde las consultas.

## Parte 2: configuración del backend

En `aquachile-backend/src/main/resources/application-local.properties` (el archivo de las credenciales, que git ignora) agrega esta línea con tu clave. Con eso la IA queda activa:

```
app.ia.api-key=gsk_tu_clave_aqui
```

Luego reinicia el backend. En la consola debe aparecer:

```
Asistente de IA activado (Groq, modelo openai/gpt-oss-120b)
```

Si en cambio dice `Asistente de IA desactivado: falta la clave`, el backend no encontró la línea: revisa que esté en ese archivo, sin espacios antes de `app`, y que el archivo esté guardado. Para apagar la IA sin borrar la clave, agrega `app.ia.enabled=false`.

En la aplicación, el botón **Asistente** aparece abajo a la derecha. Si al abrirlo dice que no está activado, el backend no tiene la clave.

Opcional: el modelo por defecto es `openai/gpt-oss-120b`. Para usar otro, agrega `app.ia.modelo=` con el nombre de un modelo de la lista de <https://console.groq.com/docs/models>. Si Groq no permite el modelo, el asistente muestra el mensaje de Groq y la lista de modelos que tu clave sí puede usar.

## Errores frecuentes

| Mensaje en pantalla | Causa | Qué hacer |
|---|---|---|
| "La clave de Groq no es válida" | La clave está mal copiada o fue eliminada | Crea una clave nueva y reemplázala en `application-local.properties` |
| "Groq no permite usar el modelo ..." | El modelo no existe, fue retirado o está bloqueado para tu proyecto de Groq | Elige uno de los modelos que lista el mensaje y configúralo con `app.ia.modelo` |
| "Se alcanzó el límite por minuto de uso gratuito de Groq" | El plan gratuito limita las consultas y tokens por minuto | Espera un minuto y vuelve a intentar |
| "Se alcanzó el límite diario de uso gratuito de la IA (Groq)" | Se usaron los tokens o consultas del día | Espera la hora que indica el aviso; mientras tanto el sistema no vuelve a llamar a Groq |
| "No se encontró texto en el CV" | El CV es una imagen escaneada | Pide el CV en PDF con texto o en DOCX |
| "El análisis con IA solo lee CV en PDF o DOCX" | El CV es un `.doc` antiguo | Pide el CV en PDF o DOCX |

## Aviso del límite diario

El plan gratuito de Groq tiene un límite diario (para `openai/gpt-oss-120b`: 1.000 consultas y 200.000 tokens al día). Para que no se agote por sorpresa:

- Después de cada consulta, el backend suma los tokens usados y lee las consultas restantes que informa Groq.
- `GET /ia/estado` devuelve ese uso (`uso.nivel` = `NORMAL`, `ALTO` o `AGOTADO`).
- Desde el **80 %** del límite, el análisis de CV y el asistente muestran "Queda poco uso de IA por hoy".
- Si Groq responde que se agotó el límite diario, se muestra desde qué hora vuelve a estar disponible y los botones quedan desactivados hasta entonces.

La cuenta de tokens es una estimación del servidor: parte de cero cada día (hora UTC) y al reiniciar el backend. Si se usa otro modelo con otro límite, se ajusta con `app.ia.limite-tokens-dia` (o la variable `GROQ_LIMITE_TOKENS_DIA` en Render).
