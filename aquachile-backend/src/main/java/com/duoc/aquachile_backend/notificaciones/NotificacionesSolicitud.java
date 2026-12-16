package com.duoc.aquachile_backend.notificaciones;

import com.duoc.aquachile_backend.auth.Rol;
import com.duoc.aquachile_backend.auth.Usuario;
import com.duoc.aquachile_backend.auth.UsuarioRepository;
import com.duoc.aquachile_backend.correo.ServicioCorreo;
import com.duoc.aquachile_backend.correo.TipoCorreo;
import com.duoc.aquachile_backend.solicitud.SolicitudService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Correos del proceso. Se envian solo cuando el cambio ya quedo guardado (AFTER_COMMIT) y en segundo
 * plano (@Async): si el correo falla o tarda, la operacion se completa igual y el resultado queda en el
 * registro de correos (ServicioCorreo).
 *
 * Al postulante se le informa con lenguaje respetuoso y sin datos internos: nunca recibe el motivo de
 * un descarte, el puntaje de la IA ni el contenido del informe. Ningun correo adjunta el CV.
 */
@Component
public class NotificacionesSolicitud {

    private static final String PIE_INTERNO =
            "Este es un aviso automático del sistema de evaluaciones psicolaborales de AquaChile.";
    private static final String PIE_POSTULANTE =
            "Equipo de Reclutamiento y Selección\nAquaChile";

    private final ServicioCorreo correo;
    private final UsuarioRepository usuarios;
    private final String frontendUrl;

    public NotificacionesSolicitud(ServicioCorreo correo, UsuarioRepository usuarios,
                                   @Value("${app.frontend-url}") String frontendUrl) {
        this.correo = correo;
        this.usuarios = usuarios;
        this.frontendUrl = frontendUrl;
    }

    // ---------- Postulaciones ----------

    /** Confirma al postulante que su postulacion llego y avisa a los analistas que hay una nueva. */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void postulacionRecibida(PostulacionRecibidaEvento evento) {
        correo.enviar(TipoCorreo.POSTULACION_RECIBIDA, evento.correo(), "Recibimos tu postulación - AquaChile", """
                Hola %s:

                Recibimos tu postulación N° %d al cargo de %s. Gracias por tu interés en formar parte de AquaChile.

                El equipo de Reclutamiento y Selección revisará tus antecedentes. Si tu perfil avanza en el \
                proceso, te contactaremos a este correo o al teléfono que indicaste.

                %s""".formatted(evento.nombre(), evento.postulacionId(), evento.cargo(), PIE_POSTULANTE));

        for (Usuario analista : usuarios.findByRolAndActivoTrueOrderByNombreAsc(Rol.ANALISTA_RECLUTAMIENTO)) {
            correo.enviar(TipoCorreo.POSTULACION_NUEVA, analista.getEmail(),
                    "Nueva postulación N° " + evento.postulacionId() + " - AquaChile", """
                    Hola %s:

                    Llegó una nueva postulación desde el portal de empleos.

                    Postulante: %s
                    Cargo: %s

                    Revísala aquí: %s

                    %s""".formatted(analista.getNombre(), evento.nombre(), evento.cargo(),
                    frontendUrl + "/postulaciones/" + evento.postulacionId(), PIE_INTERNO));
        }
    }

    /** Respuesta respetuosa al postulante que no sigue en el proceso. No incluye el motivo interno. */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void postulacionDescartada(PostulacionDescartadaEvento evento) {
        correo.enviar(TipoCorreo.POSTULACION_DESCARTADA, evento.correo(), "Tu postulación a " + evento.cargo() + " - AquaChile", """
                Hola %s:

                Gracias por postular al cargo de %s y por el tiempo que dedicaste al proceso.

                Después de revisar con atención los antecedentes recibidos, en esta oportunidad decidimos \
                continuar con otros perfiles que se ajustan más a los requisitos específicos del cargo.

                Tus antecedentes quedan en nuestros registros y te invitamos a postular a futuras ofertas \
                publicadas en nuestro portal de empleos: %s

                Te deseamos mucho éxito.

                %s""".formatted(evento.nombre(), evento.cargo(), frontendUrl + "/empleos", PIE_POSTULANTE));
    }

    // ---------- Solicitudes ----------

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void solicitudCreada(SolicitudCreadaEvento evento) {
        DatosSolicitudCorreo d = evento.datos();
        correo.enviar(TipoCorreo.SOLICITUD_CREADA, d.analistaEmail(), "Solicitud #" + d.solicitudId() + " creada - AquaChile", """
                Hola %s:

                Creaste la solicitud de evaluación psicolaboral #%d.

                Candidato: %s
                Cargo: %s (%s)
                Evaluador responsable: %s

                Puedes seguir su avance aquí: %s

                %s""".formatted(d.analistaNombre(), d.solicitudId(), d.candidatoNombre(), d.cargo(), d.familiaCargo(),
                d.evaluadorNombre(), enlace(d), PIE_INTERNO));
        avisarEvaluador(d, "Creada por: " + d.analistaNombre());
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void evaluadorReasignado(EvaluadorReasignadoEvento evento) {
        avisarEvaluador(evento.datos(), "Te la asignó: " + evento.reasignadaPor());
    }

    /** Cierre del proceso: al candidato (sin resultados) y, si finalizo, al analista para que revise el informe. */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void solicitudCerrada(SolicitudCerradaEvento evento) {
        DatosSolicitudCorreo d = evento.datos();
        if (evento.finalizada()) {
            correo.enviar(TipoCorreo.PROCESO_FINALIZADO, evento.candidatoCorreo(),
                    "Tu evaluación psicolaboral concluyó - AquaChile", """
                    Hola %s:

                    Te informamos que tu evaluación psicolaboral para el cargo de %s concluyó. Gracias por tu \
                    disposición durante la entrevista.

                    El equipo de Reclutamiento y Selección revisará los antecedentes del proceso y te contactará \
                    para informarte los siguientes pasos.

                    %s""".formatted(d.candidatoNombre(), d.cargo(), PIE_POSTULANTE));
            correo.enviar(TipoCorreo.PROCESO_FINALIZADO, d.analistaEmail(),
                    "Solicitud #" + d.solicitudId() + " finalizada - AquaChile", """
                    Hola %s:

                    %s finalizó la solicitud #%d de %s (%s). El informe psicolaboral ya está disponible.

                    Revísalo aquí: %s

                    %s""".formatted(d.analistaNombre(), d.evaluadorNombre(), d.solicitudId(), d.candidatoNombre(),
                    d.cargo(), enlace(d), PIE_INTERNO));
        } else {
            correo.enviar(TipoCorreo.PROCESO_CERRADO, evento.candidatoCorreo(),
                    "Actualización de tu proceso de evaluación - AquaChile", """
                    Hola %s:

                    Te informamos que el proceso de evaluación psicolaboral para el cargo de %s fue cerrado.

                    Agradecemos sinceramente tu interés y el tiempo dedicado. Si tienes dudas, el equipo de \
                    Reclutamiento y Selección podrá orientarte.

                    %s""".formatted(d.candidatoNombre(), d.cargo(), PIE_POSTULANTE));
        }
    }

    // ---------- Entrevistas ----------

    /**
     * Agendada, reprogramada o cancelada: el candidato recibe los datos (fecha en hora de Chile y enlace de
     * Meet si es online). La invitacion de Google Calendar llega aparte, enviada por Google.
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void entrevista(EntrevistaEvento e) {
        String fecha = SolicitudService.formatear(e.inicio()) + " a " + SolicitudService.formatear(e.fin()).substring(11);
        String donde = e.enlaceMeet() != null ? "Online por Google Meet: " + e.enlaceMeet()
                : ("ONLINE".equals(e.modalidad()) ? "Online: " : "Presencial: ") + e.lugar();
        switch (e.tipo()) {
            case ENTREVISTA_CANCELADA -> correo.enviar(e.tipo(), e.candidatoCorreo(),
                    "Entrevista cancelada - AquaChile", """
                    Hola %s:

                    La entrevista psicolaboral para el cargo de %s del %s fue cancelada.

                    Si corresponde reprogramarla, te contactaremos con una nueva fecha. Disculpa las molestias.

                    %s""".formatted(e.candidatoNombre(), e.cargo(), fecha, PIE_POSTULANTE));
            case ENTREVISTA_REPROGRAMADA -> correo.enviar(e.tipo(), e.candidatoCorreo(),
                    "Tu entrevista cambió de fecha - AquaChile", """
                    Hola %s:

                    Tu entrevista psicolaboral para el cargo de %s fue reprogramada.

                    Nueva fecha: %s (hora de Chile)
                    Lugar: %s
                    Entrevistador(a): %s

                    También recibirás la invitación actualizada de Google Calendar.

                    %s""".formatted(e.candidatoNombre(), e.cargo(), fecha, donde, e.evaluadorNombre(), PIE_POSTULANTE));
            default -> correo.enviar(TipoCorreo.ENTREVISTA_AGENDADA, e.candidatoCorreo(),
                    "Tu entrevista psicolaboral - AquaChile", """
                    Hola %s:

                    Tu postulación al cargo de %s avanzó a la etapa de evaluación psicolaboral.

                    Fecha: %s (hora de Chile)
                    Lugar: %s
                    Entrevistador(a): %s

                    También recibirás una invitación de Google Calendar. Si no puedes asistir, responde a esa \
                    invitación para que podamos reprogramarla.

                    %s""".formatted(e.candidatoNombre(), e.cargo(), fecha, donde, e.evaluadorNombre(), PIE_POSTULANTE));
        }
    }

    private void avisarEvaluador(DatosSolicitudCorreo d, String origen) {
        correo.enviar(TipoCorreo.SOLICITUD_ASIGNADA, d.evaluadorEmail(),
                "Se te asignó la solicitud #" + d.solicitudId() + " - AquaChile", """
                Hola %s:

                Se te asignó la solicitud de evaluación psicolaboral #%d.

                Candidato: %s
                Cargo: %s (%s)
                %s

                El siguiente paso es agendar la entrevista con el candidato: %s

                %s""".formatted(d.evaluadorNombre(), d.solicitudId(), d.candidatoNombre(), d.cargo(), d.familiaCargo(),
                origen, enlace(d), PIE_INTERNO));
    }

    private String enlace(DatosSolicitudCorreo d) {
        return frontendUrl + "/solicitudes/" + d.solicitudId();
    }
}
