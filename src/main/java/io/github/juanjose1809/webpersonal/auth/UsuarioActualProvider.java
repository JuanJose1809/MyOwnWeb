package io.github.juanjose1809.webpersonal.auth;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Único lugar que sabe cómo averiguar quién es el usuario actual. Antes de
 * que existiera el login leía "el primer usuario de la tabla"; ahora lee la
 * sesión real de Spring Security, sin que gym (ni los demás módulos) tengan
 * que cambiar nada en cómo la usan.
 */
@Component
public class UsuarioActualProvider {

    private final UsuarioRepository usuarioRepository;

    public UsuarioActualProvider(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    public Usuario obtener() {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion == null || !autenticacion.isAuthenticated()) {
            throw new IllegalStateException("No hay una sesión iniciada.");
        }
        return usuarioRepository.findByNombreUsuario(autenticacion.getName())
                .orElseThrow(() -> new IllegalStateException("El usuario de la sesión ya no existe."));
    }
}
