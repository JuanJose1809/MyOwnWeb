package io.github.juanjose1809.webpersonal.comun;

import io.github.juanjose1809.webpersonal.auth.Usuario;
import io.github.juanjose1809.webpersonal.auth.UsuarioDatosIniciales;
import io.github.juanjose1809.webpersonal.auth.UsuarioRepository;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * Regla 15 de docs/specs/login.md: la demo nunca se ve vieja ni vacía. Al abrir
 * la aplicación y cada madrugada se crean de nuevo sus datos inventados. No se
 * pierde nada de nadie: la demo es de solo lectura y solo se toca esa cuenta.
 */
@Component
@EnableScheduling
public class RenovadorDeDemo {

    private final UsuarioRepository usuarioRepository;
    private final List<DatosDemo> modulos;
    private final Clock reloj;

    public RenovadorDeDemo(UsuarioRepository usuarioRepository, List<DatosDemo> modulos, Clock reloj) {
        this.usuarioRepository = usuarioRepository;
        this.modulos = modulos;
        this.reloj = reloj;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(cron = "0 1 0 * * *", zone = RelojConfig.ZONA)
    @Transactional
    public void renovar() {
        LocalDate hoy = LocalDate.now(reloj);
        usuarioRepository.findByNombreUsuario(UsuarioDatosIniciales.USUARIO_DEMO)
                .filter(Usuario::isEsDemo)
                .ifPresent(demo -> modulos.forEach(modulo -> modulo.renovar(demo, hoy)));
    }
}
