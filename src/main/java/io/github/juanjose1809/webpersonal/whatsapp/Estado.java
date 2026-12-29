package io.github.juanjose1809.webpersonal.whatsapp;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** En qué paso va la conversación (por ejemplo "gym.series") y lo elegido hasta ahora. */
record Estado(String paso, Map<String, String> datos) {

    static final Estado MENU = new Estado("menu", Map.of());

    Estado {
        datos = Map.copyOf(datos);
    }

    Estado(String paso) {
        this(paso, Map.of());
    }

    String apartado() {
        return paso.split("\\.")[0];
    }

    long numero(String clave) {
        return Long.parseLong(datos.get(clave));
    }

    Estado con(String clave, Object valor) {
        Map<String, String> nuevos = new HashMap<>(datos);
        nuevos.put(clave, valor.toString());
        return new Estado(paso, nuevos);
    }

    /**
     * Recuerda qué ids se mostraron y en qué orden. Así, si la lista cambia en la
     * web antes de que llegue la respuesta, el 2 sigue siendo el 2 que se vio.
     */
    Estado conOpciones(List<Long> ids) {
        return con("opciones", ids.stream().map(String::valueOf).collect(Collectors.joining(",")));
    }

    List<Long> opciones() {
        String texto = datos.getOrDefault("opciones", "");
        return texto.isEmpty() ? List.of() : Arrays.stream(texto.split(",")).map(Long::valueOf).toList();
    }
}
