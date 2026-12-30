package io.github.juanjose1809.webpersonal.bot;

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

/** Reglas 19 a 22 de whatsapp.md: unir un WhatsApp o un Telegram a una cuenta con un código de la web. */
@Service
class ConexionService {

    static final Duration VIGENCIA = Duration.ofMinutes(10);

    /** Sin 0, O, 1, I ni L, que se confunden al copiarlos a mano. */
    private static final String LETRAS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final int LARGO = 8;

    private final SecureRandom azar = new SecureRandom();
    private final ConexionBotRepository conexiones;
    private final CodigoBotRepository codigos;
    private final UsuarioActualProvider usuarioActualProvider;

    ConexionService(ConexionBotRepository conexiones, CodigoBotRepository codigos,
                    UsuarioActualProvider usuarioActualProvider) {
        this.conexiones = conexiones;
        this.codigos = codigos;
        this.usuarioActualProvider = usuarioActualProvider;
    }

    boolean conectado(Canal canal) {
        return conexiones.existsByUsuarioIdAndCanal(usuarioActualProvider.obtener().getId(), canal);
    }

    /** Vacío si la cuenta ya está conectada en ese canal. Pedir otro código anula el anterior. */
    @Transactional
    Optional<String> crearCodigo(Canal canal) {
        Usuario usuario = usuarioActualProvider.obtener();
        if (usuario.isEsDemo() || conexiones.existsByUsuarioIdAndCanal(usuario.getId(), canal)) {
            return Optional.empty();
        }
        StringBuilder codigo = new StringBuilder();
        for (int i = 0; i < LARGO; i++) {
            codigo.append(LETRAS.charAt(azar.nextInt(LETRAS.length())));
        }
        CodigoBot guardado = codigos.findByUsuarioIdAndCanal(usuario.getId(), canal)
                .orElseGet(() -> new CodigoBot(usuario, canal));
        guardado.renovar(hash(codigo.toString()), Instant.now().plus(VIGENCIA));
        codigos.save(guardado);
        return Optional.of(codigo.toString());
    }

    @Transactional
    void desconectar(Canal canal) {
        conexiones.deleteByUsuarioIdAndCanal(usuarioActualProvider.obtener().getId(), canal);
    }

    /** Une a la persona con la cuenta del código, que deja de servir. Vacío si el código no es válido. */
    @Transactional
    Optional<ConexionBot> conectar(Canal canal, String personaId, String codigo, Instant ahora) {
        return codigos.findByCodigoHashAndCanalAndVenceEnAfter(
                        hash(codigo.toUpperCase(Locale.ROOT)), canal, Instant.now())
                .filter(valido -> !conexiones.existsByUsuarioIdAndCanal(valido.getUsuario().getId(), canal))
                .map(valido -> {
                    codigos.delete(valido);
                    return conexiones.save(new ConexionBot(valido.getUsuario(), canal, personaId, ahora));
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
