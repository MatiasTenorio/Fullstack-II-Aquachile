package com.duoc.aquachile_backend.correo;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Plantilla HTML de los correos: encabezado con los colores de AquaChile, el texto en parrafos
 * (los enlaces quedan clickeables) y un pie con el aviso de correo automatico. El texto plano se
 * envia igual, para clientes de correo que no muestran HTML.
 */
public final class PlantillaCorreo {

    private static final Pattern ENLACE = Pattern.compile("https?://[^\\s<]+");

    private PlantillaCorreo() {
    }

    public static String html(String asunto, String texto) {
        StringBuilder cuerpo = new StringBuilder();
        for (String parrafo : texto.strip().split("\\n\\s*\\n")) {
            String linea = enlaces(escapar(parrafo.strip())).replace("\n", "<br>");
            cuerpo.append("<p style=\"margin:0 0 14px\">").append(linea).append("</p>");
        }
        return """
                <!DOCTYPE html>
                <html lang="es"><body style="margin:0;background:#f3f6f9;font-family:Arial,Helvetica,sans-serif;color:#1f2d3d">
                <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="background:#f3f6f9;padding:24px 0">
                <tr><td align="center">
                <table role="presentation" width="600" cellspacing="0" cellpadding="0" style="max-width:600px;background:#ffffff;border-radius:8px;overflow:hidden">
                <tr><td style="background:#0b3a5b;color:#ffffff;padding:18px 28px;font-size:20px;font-weight:bold">AquaChile</td></tr>
                <tr><td style="padding:8px 28px 0;font-size:13px;color:#5b6b7b">%s</td></tr>
                <tr><td style="padding:18px 28px 10px;font-size:15px;line-height:1.5">%s</td></tr>
                <tr><td style="padding:14px 28px;background:#eef3f7;font-size:12px;color:#5b6b7b">
                Correo automático del sistema de reclutamiento y evaluación psicolaboral de AquaChile. No respondas este mensaje.
                </td></tr>
                </table>
                </td></tr></table>
                </body></html>
                """.formatted(escapar(asunto), cuerpo);
    }

    static String escapar(String texto) {
        return texto.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private static String enlaces(String texto) {
        Matcher m = ENLACE.matcher(texto);
        StringBuilder salida = new StringBuilder();
        while (m.find()) {
            String url = m.group();
            m.appendReplacement(salida, Matcher.quoteReplacement(
                    "<a href=\"" + url + "\" style=\"color:#0b6fa4\">" + url + "</a>"));
        }
        m.appendTail(salida);
        return salida.toString();
    }
}
