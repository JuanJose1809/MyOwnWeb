package io.github.juanjose1809.webpersonal.whatsapp;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Meta firma cada mensaje con el secreto de la app (encabezado
 * X-Hub-Signature-256). Se calcula sobre los bytes exactos que llegaron: si se
 * leyera el JSON y se volviera a escribir, la firma ya no coincidiría.
 */
final class FirmaWhatsapp {

    private static final String PREFIJO = "sha256=";

    private FirmaWhatsapp() {
    }

    static String firmar(byte[] cuerpo, String secreto) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secreto.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return PREFIJO + HexFormat.of().formatHex(mac.doFinal(cuerpo));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** Compara siempre en el mismo tiempo, para no dar pistas de cuánto coincide. */
    static boolean esValida(byte[] cuerpo, String firma, String secreto) {
        return firma != null && iguales(firmar(cuerpo, secreto), firma);
    }

    static boolean iguales(String uno, String otro) {
        return MessageDigest.isEqual(uno.getBytes(StandardCharsets.UTF_8), otro.getBytes(StandardCharsets.UTF_8));
    }
}
