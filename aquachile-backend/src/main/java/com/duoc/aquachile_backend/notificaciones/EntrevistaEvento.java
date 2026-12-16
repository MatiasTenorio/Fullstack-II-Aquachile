package com.duoc.aquachile_backend.notificaciones;

import com.duoc.aquachile_backend.auth.Usuario;
import com.duoc.aquachile_backend.correo.TipoCorreo;
import com.duoc.aquachile_backend.entrevista.Entrevista;
import com.duoc.aquachile_backend.solicitud.Solicitud;
import java.time.Instant;

/**
 * Entrevista agendada, reprogramada o cancelada: se avisa al candidato. Copia los datos al momento del
 * cambio porque el correo se envia despues, fuera de la transaccion.
 */
public record EntrevistaEvento(TipoCorreo tipo, Long solicitudId, String candidatoNombre, String candidatoCorreo,
                               String cargo, String evaluadorNombre, Instant inicio, Instant fin, String modalidad,
                               String lugar, String enlaceMeet) {

    public static EntrevistaEvento de(TipoCorreo tipo, Entrevista entrevista) {
        Solicitud s = entrevista.getSolicitud();
        Usuario evaluador = s.getResponsable();
        return new EntrevistaEvento(tipo, s.getId(), s.getCandidato().getNombre(), s.getCandidato().getCorreo(),
                s.getCargo(), evaluador != null ? evaluador.getNombre() : null, entrevista.getInicio(),
                entrevista.getFin(), entrevista.getModalidad().name(), entrevista.getUbicacion(), entrevista.getMeetUrl());
    }
}
