package io.github.juanjose1809.webpersonal.gym;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/gym/grupos-musculares")
public class GrupoMuscularController {

    private final GrupoMuscularRepository grupoMuscularRepository;
    private final EntrenamientoService entrenamientoService;

    public GrupoMuscularController(GrupoMuscularRepository grupoMuscularRepository,
                                    EntrenamientoService entrenamientoService) {
        this.grupoMuscularRepository = grupoMuscularRepository;
        this.entrenamientoService = entrenamientoService;
    }

    @GetMapping
    public List<GrupoMuscularResponse> listar() {
        return grupoMuscularRepository.findAll().stream()
                .map(GrupoMuscularResponse::de)
                .toList();
    }

    @GetMapping("/{id}/ultimo-entrenamiento")
    public ResponseEntity<UltimoEntrenamientoResponse> ultimoEntrenamiento(@PathVariable Long id) {
        return entrenamientoService.obtenerUltimoPorGrupoMuscular(id)
                .map(UltimoEntrenamientoResponse::de)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }
}
