package io.github.juanjose1809.webpersonal.gym;

public record GrupoMuscularResponse(Long id, String nombre) {

    static GrupoMuscularResponse de(GrupoMuscular grupoMuscular) {
        return new GrupoMuscularResponse(grupoMuscular.getId(), grupoMuscular.getNombre());
    }
}
