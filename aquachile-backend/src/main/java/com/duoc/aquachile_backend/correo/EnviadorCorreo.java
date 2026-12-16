package com.duoc.aquachile_backend.correo;

/**
 * Envio de correos. Se elige con app.mail.enabled y app.mail.proveedor:
 * - CorreoConsola (enabled=false, por defecto): solo lo escribe en el log.
 * - CorreoSmtp (enabled=true, proveedor=smtp): Gmail u otro servidor SMTP. Uso local.
 * - CorreoResend (enabled=true, proveedor=resend): API HTTP de Resend. Uso en Render, que bloquea SMTP.
 * El resto del sistema no lo usa directamente: pasa por ServicioCorreo, que registra cada envio.
 */
public interface EnviadorCorreo {

    /** Lanza una excepcion si el correo no se pudo enviar. */
    void enviar(String destinatario, String asunto, String texto);
}
