package com.duoc.aquachile_backend.correo;

import java.util.Locale;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Punto unico para enviar correos. Ademas de enviar:
 * - Modo demostracion (app.mail.redirigir-a): Resend sin dominio propio solo entrega al correo de la
 *   cuenta, asi que todos los correos se envian a esa direccion indicando a quien iban dirigidos.
 * - Protege direcciones que no deben recibir correo: dominios reservados (@...test) y el dominio
 *   corporativo simulado (@aquachile.cl, que pertenece a la empresa real): sin redireccion se omiten.
 * - Registra cada intento (destinatario, resultado y error) en correos_enviados, en una transaccion
 *   propia para que el registro quede aunque la operacion que lo genero falle despues.
 * Nunca adjunta archivos (los CV no viajan por correo).
 */
@Slf4j
@Service
public class ServicioCorreo {

    private static final Set<String> DOMINIOS_RESERVADOS = Set.of("test", "example", "invalid", "localhost");

    private final EnviadorCorreo enviador;
    private final CorreoEnviadoRepository registro;
    private final TransactionTemplate transaccionPropia;
    private final boolean envioReal;
    private final String proveedor;
    private final String redirigirA;
    private final String dominioCorporativo;

    public ServicioCorreo(EnviadorCorreo enviador, CorreoEnviadoRepository registro, PlatformTransactionManager transacciones,
                          @Value("${app.mail.enabled:false}") boolean envioReal,
                          @Value("${app.mail.proveedor:smtp}") String proveedor,
                          @Value("${app.mail.redirigir-a:}") String redirigirA,
                          @Value("${app.auth.dominio-corporativo:aquachile.cl}") String dominioCorporativo) {
        this.enviador = enviador;
        this.registro = registro;
        this.transaccionPropia = new TransactionTemplate(transacciones);
        this.transaccionPropia.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.envioReal = envioReal;
        this.proveedor = envioReal ? proveedor : "consola";
        this.redirigirA = redirigirA == null || redirigirA.isBlank() ? null : redirigirA.trim();
        this.dominioCorporativo = dominioCorporativo.toLowerCase(Locale.ROOT);
    }

    /** Envia el correo y registra el resultado. Devuelve true si quedo enviado; nunca lanza excepciones. */
    public boolean enviar(TipoCorreo tipo, String destinatario, String asunto, String texto) {
        if (destinatario == null || destinatario.isBlank()) {
            return false;
        }
        String para = destinatario.trim();
        String entregarA = para;
        String cuerpo = texto;
        if (redirigirA != null) {
            entregarA = redirigirA;
            cuerpo = """
                    [Modo demostración] Este correo estaba dirigido a %s. Resend, en su plan gratuito y sin dominio \
                    propio, solo entrega a la cuenta registrada, por eso llega a esta bandeja.

                    %s""".formatted(para, texto);
        } else if (envioReal && noDebeRecibir(para)) {
            guardar(tipo, para, null, asunto, EstadoEnvio.OMITIDO,
                    "Dirección de prueba o del dominio corporativo simulado: no se envía sin modo demostración");
            log.info("No se envía \"{}\" a {}: es una dirección de prueba", asunto, para);
            return false;
        }
        try {
            enviador.enviar(entregarA, asunto, cuerpo);
            guardar(tipo, para, entregarA, asunto, EstadoEnvio.ENVIADO, null);
            return true;
        } catch (RuntimeException e) {
            log.error("No se pudo enviar \"{}\" a {}: {}", asunto, entregarA, e.getMessage());
            guardar(tipo, para, entregarA, asunto, EstadoEnvio.ERROR, e.getMessage());
            return false;
        }
    }

    boolean noDebeRecibir(String email) {
        String dominio = email.substring(email.lastIndexOf('@') + 1).toLowerCase(Locale.ROOT);
        String tld = dominio.substring(dominio.lastIndexOf('.') + 1);
        return DOMINIOS_RESERVADOS.contains(tld) || "localhost".equals(dominio)
                || dominio.equals(dominioCorporativo) || dominio.endsWith("." + dominioCorporativo);
    }

    private void guardar(TipoCorreo tipo, String para, String entregadoA, String asunto, EstadoEnvio estado, String detalle) {
        try {
            transaccionPropia.executeWithoutResult(s -> {
                CorreoEnviado c = new CorreoEnviado();
                c.setTipo(tipo);
                c.setDestinatario(recortar(para, 200));
                c.setEntregadoA(recortar(entregadoA, 200));
                c.setAsunto(recortar(asunto, 300));
                c.setEstado(estado);
                c.setDetalle(recortar(detalle, 500));
                c.setProveedor(proveedor);
                registro.save(c);
            });
        } catch (RuntimeException e) {
            log.warn("No se pudo guardar el registro del correo \"{}\": {}", asunto, e.getMessage());
        }
    }

    private static String recortar(String texto, int maximo) {
        return texto == null || texto.length() <= maximo ? texto : texto.substring(0, maximo);
    }
}
