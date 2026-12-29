package io.github.juanjose1809.webpersonal.auth;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;

/**
 * Regla 20 de docs/specs/login.md: 10 fallos en 15 minutos desde una misma
 * conexión, y esa conexión espera. Se cuenta por conexión y nunca por cuenta:
 * si fuera por cuenta, cualquiera podría dejar por fuera a otra persona
 * fallando con su nombre.
 *
 * Vive en memoria: al reiniciar la aplicación, la cuenta empieza de cero.
 */
@Component
public class LimiteIntentos {

    static final int MAXIMO_DE_FALLOS = 10;
    static final Duration VENTANA = Duration.ofMinutes(15);

    private record Fallos(int cuantos, Instant vence) {
    }

    private final Map<String, Fallos> porConexion = new HashMap<>();
    private final Clock reloj;
    private final String encabezadoIp;

    /**
     * @param encabezadoIp dónde pone el proxy la dirección del visitante; vacío
     *                     si no hay proxy. Tiene que ser uno que el visitante no
     *                     pueda inventar, o se saltaría el límite.
     */
    public LimiteIntentos(Clock reloj, @Value("${intentos.encabezado-ip}") String encabezadoIp) {
        this.reloj = reloj;
        this.encabezadoIp = encabezadoIp;
    }

    /**
     * Se llama antes de comprobar la clave y lo cuenta ya como fallo, para que
     * muchos envíos a la vez no pasen todos. Si sale bien, se usa {@link #descontar}.
     */
    synchronized void contar(HttpServletRequest solicitud) {
        Instant ahora = reloj.instant();
        porConexion.values().removeIf(fallos -> !ahora.isBefore(fallos.vence()));

        String conexion = conexion(solicitud);
        Fallos previos = porConexion.getOrDefault(conexion, new Fallos(0, ahora.plus(VENTANA)));
        if (previos.cuantos() >= MAXIMO_DE_FALLOS) {
            throw new DemasiadosIntentosException(Duration.between(ahora, previos.vence()));
        }
        porConexion.put(conexion, new Fallos(previos.cuantos() + 1, previos.vence()));
    }

    /** Quita solo este intento: acertar no borra los fallos anteriores. */
    synchronized void descontar(HttpServletRequest solicitud) {
        porConexion.computeIfPresent(conexion(solicitud), (conexion, fallos) ->
                fallos.cuantos() <= 1 ? null : new Fallos(fallos.cuantos() - 1, fallos.vence()));
    }

    private String conexion(HttpServletRequest solicitud) {
        String delProxy = encabezadoIp.isEmpty() ? null : solicitud.getHeader(encabezadoIp);
        String ip = delProxy == null || delProxy.isBlank() ? solicitud.getRemoteAddr() : delProxy.strip();
        return ip.contains(":") ? redIpv6(ip) : ip;
    }

    /** En IPv6 cada casa recibe millones de direcciones: se cuenta la red (/64), no cada una. */
    private static String redIpv6(String ip) {
        try {
            byte[] direccion = InetAddress.getByName(ip).getAddress();
            return direccion.length == 16 ? HexFormat.of().formatHex(Arrays.copyOf(direccion, 8)) : ip;
        } catch (UnknownHostException noEsUnaDireccion) {
            return ip;
        }
    }
}
