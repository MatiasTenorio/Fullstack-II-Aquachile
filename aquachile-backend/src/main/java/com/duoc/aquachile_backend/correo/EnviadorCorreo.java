package com.duoc.aquachile_backend.correo;

/**
 * Envio de correos. Se elige con app.mail.enabled y app.mail.proveedor:
 * - CorreoConsola (enabled=false, por defecto): solo lo escribe en el log.
 * - CorreoSmtp (enabled=true, proveedor=smtp): Gmail u otro servidor SMTP. Uso local.
 * - CorreoBrevo (enabled=true, proveedor=brevo): API HTTP de Brevo. Uso en Render, que bloquea SMTP en su plan gratuito.
 */
public interface EnviadorCorreo {

    /** Lanza una excepcion si el correo no se pudo enviar. */
    void enviar(String destinatario, String asunto, String texto);
}
