package com.duoc.aquachile_backend.correo;

import static org.mockito.Mockito.mock;

import java.util.ArrayList;
import java.util.List;
import org.springframework.transaction.PlatformTransactionManager;

/** ServicioCorreo con un envio falso que guarda los correos en una lista, para pruebas sin Spring. */
public final class CorreoPrueba {

    public record Enviado(String para, String asunto, String texto) {
    }

    public final List<Enviado> enviados = new ArrayList<>();
    public final List<CorreoEnviado> registros = new ArrayList<>();
    public final CorreoEnviadoRepository repositorio = mock(CorreoEnviadoRepository.class, invocacion -> {
        if (invocacion.getMethod().getName().equals("save")) {
            CorreoEnviado c = invocacion.getArgument(0);
            registros.add(c);
            return c;
        }
        return null;
    });

    /** Envio falso; si el destinatario empieza con "falla" lanza un error como lo haria Resend. */
    public final EnviadorCorreo enviador = (para, asunto, texto) -> {
        if (para.startsWith("falla")) {
            throw new IllegalStateException("Resend respondió 403: destinatario no permitido");
        }
        enviados.add(new Enviado(para, asunto, texto));
    };

    public ServicioCorreo servicio(boolean envioReal, String redirigirA) {
        return new ServicioCorreo(enviador, repositorio, mock(PlatformTransactionManager.class), envioReal, "resend",
                redirigirA, "aquachile.cl");
    }
}
