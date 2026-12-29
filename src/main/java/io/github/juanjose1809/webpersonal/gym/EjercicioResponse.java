package io.github.juanjose1809.webpersonal.gym;

public record EjercicioResponse(Long id, String nombre, Long grupoMuscularId) {

    static EjercicioResponse de(Ejercicio ejercicio) {
        return new EjercicioResponse(ejercicio.getId(), ejercicio.getNombre(), ejercicio.getGrupoMuscular().getId());
    }
}
