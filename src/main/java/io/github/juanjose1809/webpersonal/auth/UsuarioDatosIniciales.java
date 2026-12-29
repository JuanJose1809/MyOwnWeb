package io.github.juanjose1809.webpersonal.auth;

import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Regla 6 de docs/specs/login.md: cuenta demo fija, de solo lectura, con
 * datos inventados, para que un reclutador entre sin crear cuenta.
 */
@Component
public class UsuarioDatosIniciales implements CommandLineRunner {

    public static final String USUARIO_DEMO = "demo";
    public static final String CONTRASENA_DEMO = "demo1234";

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public UsuarioDatosIniciales(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (usuarioRepository.findByNombreUsuario(USUARIO_DEMO).isEmpty()) {
            usuarioRepository.save(new Usuario(USUARIO_DEMO, passwordEncoder.encode(CONTRASENA_DEMO), true));
        }
    }
}
