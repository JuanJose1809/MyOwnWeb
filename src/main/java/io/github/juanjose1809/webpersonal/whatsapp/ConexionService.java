package io.github.juanjose1809.webpersonal.whatsapp;

import io.github.juanjose1809.webpersonal.auth.Usuario;
import io.github.juanjose1809.webpersonal.auth.UsuarioActualProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;

/** Reglas 19 a 22 de whatsapp.md: unir un WhatsApp a una cuenta con un código de la web. */
@Service
class ConexionService {

    static final Duration VIGENCIA = Duration.ofMinutes(10);

    /** Sin 0, O, 1, I ni L, que se confunden al copiarlos a mano. */
    private static final String LETRAS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final int LARGO = 8;

    private final SecureRandom azar = new SecureRandom();
    private final ConexionWhatsappRepository conexiones;
    private final CodigoWhatsappRepository codigos;
    private final UsuarioActualProvider usuarioActualProvider;

    ConexionService(ConexionWhatsappRepository conexiones, CodigoWhatsappRepository codigos,
                    UsuarioActualProvider usuarioActualProvider) {
        this.conexiones = conexiones;
        this.codigos = codigos;
        this.usuarioActualProvider = usuarioActualProvider;
    }

    boolean conectado() {
        return conexiones.existsByUsuarioId(usuarioActualProvider.obtener().getId());
    }

    /** Vacío si la cuenta ya tiene un WhatsApp. Pedir otro código anula el anterior. */
    @Transactional
    Optional<String> crearCodigo() {
        Usuario usuario = usuarioActualProvider.obtener();
        if (usuario.isEsDemo() || conexiones.existsByUsuarioId(usuario.getId())) {
            return Optional.empty();
        }
        StringBuilder codigo = new StringBuilder();
        for (int i = 0; i < LARGO; i++) {
            codigo.append(LETRAS.charAt(azar.nextInt(LETRAS.length())));
        }
        CodigoWhatsapp guardado = codigos.findByUsuarioId(usuario.getId()).orElseGet(() -> new CodigoWhatsapp(usuario));
        guardado.renovar(hash(codigo.toString()), Instant.now().plus(VIGENCIA));
        codigos.save(guardado);
        return Optional.of(codigo.toString());
    }

    @Transactional
    void desconectar() {
        conexiones.deleteByUsuarioId(usuarioActualProvider.obtener().getId());
    }

    /** Une el WhatsApp a la cuenta del código, que deja de servir. Vacío si el código no es válido. */
    @Transactional
    Optional<ConexionWhatsapp> conectar(String whatsappId, String codigo, Instant ahora) {
        return codigos.findByCodigoHashAndVenceEnAfter(hash(codigo.toUpperCase(Locale.ROOT)), Instant.now())
                .filter(valido -> !conexiones.existsByUsuarioId(valido.getUsuario().getId()))
                .map(valido -> {
                    codigos.delete(valido);
                    return conexiones.save(new ConexionWhatsapp(valido.getUsuario(), whatsappId, ahora));
                });
    }

    private static String hash(String codigo) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(codigo.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
