package io.github.juanjose1809.webpersonal.auth;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.regex.Pattern;

@Service
public class RegistroService {

    private static final Pattern PATRON_NOMBRE_USUARIO = Pattern.compile("^[a-zA-Z0-9_]{3,20}$");
    private static final int LONGITUD_MINIMA_CONTRASENA = 8;

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher avisos;

    public RegistroService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder,
                           ApplicationEventPublisher avisos) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.avisos = avisos;
    }

    /**
     * Reglas 9-11 de docs/specs/login.md: nombre de usuario 3-20 caracteres
     * (letras, números, guion bajo), contraseña de al menos 8 caracteres, y
     * sin duplicados. Sin tope de cuentas (regla decidida 5).
     *
     * El aviso se atiende dentro de esta misma transacción: si falla preparar
     * los datos iniciales, tampoco queda creada la cuenta.
     */
    @Transactional
    public Usuario registrar(String nombreUsuario, String contrasena) {
        if (nombreUsuario == null || !PATRON_NOMBRE_USUARIO.matcher(nombreUsuario).matches()) {
            throw new SolicitudInvalidaException(
                    "El nombre de usuario debe tener entre 3 y 20 caracteres (letras, números y guion bajo).");
        }
        if (contrasena == null || contrasena.length() < LONGITUD_MINIMA_CONTRASENA) {
            throw new SolicitudInvalidaException("La contraseña debe tener al menos 8 caracteres.");
        }
        if (usuarioRepository.findByNombreUsuario(nombreUsuario).isPresent()) {
            throw new NombreUsuarioDuplicadoException("Ese nombre de usuario ya existe.");
        }
        Usuario usuario = usuarioRepository.save(new Usuario(nombreUsuario, passwordEncoder.encode(contrasena)));
        avisos.publishEvent(new UsuarioRegistrado(usuario));
        return usuario;
    }
}
