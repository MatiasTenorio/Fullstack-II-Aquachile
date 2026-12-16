package com.duoc.aquachile_backend.auth;

import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * El acceso interno es solo para cuentas del dominio corporativo (app.auth.dominio-corporativo,
 * aquachile.cl). En el prototipo las cuentas @aquachile.cl son simuladas: no reciben correo real
 * (ver ServicioCorreo). En una version corporativa, Microsoft Entra ID haria esta validacion.
 */
@Component
public class DominioCorporativo {

    private final String dominio;

    public DominioCorporativo(@Value("${app.auth.dominio-corporativo:aquachile.cl}") String dominio) {
        this.dominio = dominio.trim().toLowerCase(Locale.ROOT);
    }

    public String getDominio() {
        return dominio;
    }

    public boolean esCorporativo(String email) {
        return email != null && email.trim().toLowerCase(Locale.ROOT).endsWith("@" + dominio);
    }

    /** Lanza 400 con un mensaje claro si el correo no es del dominio corporativo. */
    public void exigir(String email, HttpStatus estado) {
        if (!esCorporativo(email)) {
            throw new ResponseStatusException(estado,
                    "El acceso interno es solo para cuentas corporativas @" + dominio);
        }
    }
}
