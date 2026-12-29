package io.github.juanjose1809.webpersonal.pendientes;

import io.github.juanjose1809.webpersonal.auth.UsuarioRegistrado;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Regla 2: los ejemplos con los que empieza el cuadro Estudio de cada cuenta
 * nueva. A las que ya existían se los dio la migración V11.
 */
@Component
public class PendientesIniciales {

    private static final List<String> EJEMPLOS = List.of("Semestre 5", "Hábitos Atómicos", "Claude Code");

    private final PendienteRepository pendienteRepository;

    public PendientesIniciales(PendienteRepository pendienteRepository) {
        this.pendienteRepository = pendienteRepository;
    }

    @EventListener
    public void alRegistrarse(UsuarioRegistrado aviso) {
        EJEMPLOS.forEach(texto -> pendienteRepository.save(
                new Pendiente(aviso.usuario(), ListaPendientes.ESTUDIO, texto, null, null)));
    }
}
