package io.github.juanjose1809.webpersonal.whatsapp;

import io.github.juanjose1809.webpersonal.gym.Ejercicio;
import io.github.juanjose1809.webpersonal.gym.EjercicioService;
import io.github.juanjose1809.webpersonal.gym.EntrenamientoService;
import io.github.juanjose1809.webpersonal.gym.EntrenamientoService.SerieDelUltimoEntrenamiento;
import io.github.juanjose1809.webpersonal.gym.GrupoMuscular;
import io.github.juanjose1809.webpersonal.gym.GrupoMuscularRepository;
import io.github.juanjose1809.webpersonal.gym.SerieService;
import org.springframework.core.annotation.Order;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.Collectors;

/**
 * Gym por WhatsApp: grupo, última vez, ejercicio y todas las series en un solo
 * mensaje. Las reglas de gym siguen en sus servicios; aquí solo está la conversación.
 */
@Component
@Order(1)
class GymBot implements ApartadoBot {

    private static final String GRUPO = "gym.grupo";
    private static final String EJERCICIO = "gym.ejercicio";
    private static final String NUEVO = "gym.nuevo";
    private static final String SERIES = "gym.series";

    /** Hasta 9999,99, que es lo que cabe en la columna del peso. */
    private static final String PESO = "[0-9]{1,4}([.,][0-9]{1,2})?";
    private static final int LARGO_MAXIMO_NOMBRE = 255;

    private final GrupoMuscularRepository grupoMuscularRepository;
    private final EjercicioService ejercicioService;
    private final EntrenamientoService entrenamientoService;
    private final SerieService serieService;

    GymBot(GrupoMuscularRepository grupoMuscularRepository, EjercicioService ejercicioService,
           EntrenamientoService entrenamientoService, SerieService serieService) {
        this.grupoMuscularRepository = grupoMuscularRepository;
        this.ejercicioService = ejercicioService;
        this.entrenamientoService = entrenamientoService;
        this.serieService = serieService;
    }

    @Override
    public String clave() {
        return "gym";
    }

    @Override
    public String nombre() {
        return "Gym";
    }

    @Override
    public Estado inicio() {
        return new Estado(GRUPO);
    }

    @Override
    public Estado volver(Estado estado) {
        return switch (estado.paso()) {
            case NUEVO, SERIES -> ejercicios(estado.numero("grupo"));
            case EJERCICIO -> inicio();
            default -> Estado.MENU;
        };
    }

    @Override
    public Pantalla mostrar(Estado estado, LocalDate hoy) {
        return switch (estado.paso()) {
            case EJERCICIO -> mostrarEjercicios(estado);
            case NUEVO -> new Pantalla("¿Cómo se llama el ejercicio?\n0. Volver", estado);
            case SERIES -> new Pantalla(estado.datos().get("nombre")
                    + ". Peso de cada serie, en libras, separado por espacios:\n0. Volver", estado);
            default -> mostrarGrupos();
        };
    }

    private Pantalla mostrarGrupos() {
        List<GrupoMuscular> grupos = grupoMuscularRepository.findAll(Sort.by("id"));
        return new Pantalla(
                "Grupo muscular:\n" + Textos.lista(grupos.stream().map(GrupoMuscular::getNombre).toList()) + "0. Volver",
                inicio().conOpciones(grupos.stream().map(GrupoMuscular::getId).toList()));
    }

    private Pantalla mostrarEjercicios(Estado estado) {
        long grupoId = estado.numero("grupo");
        String grupo = grupoMuscularRepository.findById(grupoId).orElseThrow().getNombre();
        List<Ejercicio> ejercicios = ejercicioService.listarActivos(grupoId).stream()
                .sorted(Comparator.comparing(Ejercicio::getId)).toList();

        List<String> nombres = new ArrayList<>(ejercicios.stream().map(Ejercicio::getNombre).toList());
        nombres.add("Crear otro");
        // Después de guardar, la "última vez" sería lo que se acaba de registrar.
        String encabezado = estado.datos().containsKey("seguir")
                ? "Otro ejercicio de " + grupo + ":\n"
                : ultimaVez(grupoId, grupo) + "\n\nEjercicio:\n";
        return new Pantalla(encabezado + Textos.lista(nombres) + "0. Volver",
                estado.conOpciones(ejercicios.stream().map(Ejercicio::getId).toList()));
    }

    private String ultimaVez(long grupoId, String grupo) {
        return entrenamientoService.obtenerUltimoPorGrupoMuscular(grupoId).map(ultimo -> {
            Map<String, List<String>> pesos = ultimo.series().stream().collect(Collectors.groupingBy(
                    SerieDelUltimoEntrenamiento::ejercicio, LinkedHashMap::new,
                    Collectors.mapping(serie -> Textos.peso(serie.peso()), Collectors.toList())));
            return grupo + ", última vez (" + Textos.fecha(ultimo.fecha()) + "):\n" + pesos.entrySet().stream()
                    .map(ejercicio -> ejercicio.getKey() + ": " + String.join(" ", ejercicio.getValue()))
                    .collect(Collectors.joining("\n"));
        }).orElse(grupo + ": todavía no hay registros.");
    }

    @Override
    public Resultado responder(Estado estado, String texto, LocalDate hoy) {
        return switch (estado.paso()) {
            case EJERCICIO -> elegirEjercicio(estado, texto);
            case NUEVO -> crearEjercicio(estado, texto);
            case SERIES -> guardarSeries(estado, texto, hoy);
            default -> {
                OptionalInt elegida = Textos.opcion(texto, estado.opciones().size());
                yield elegida.isEmpty() ? Resultado.avisar(Textos.ELIGE_DE_LA_LISTA, estado)
                        : Resultado.seguir(ejercicios(estado.opciones().get(elegida.getAsInt())));
            }
        };
    }

    private Resultado elegirEjercicio(Estado estado, String texto) {
        List<Long> ids = estado.opciones();
        OptionalInt elegida = Textos.opcion(texto, ids.size() + 1);
        if (elegida.isEmpty()) {
            return Resultado.avisar(Textos.ELIGE_DE_LA_LISTA, estado);
        }
        if (elegida.getAsInt() == ids.size()) {
            return Resultado.seguir(new Estado(NUEVO).con("grupo", estado.numero("grupo")));
        }
        return buscarActivo(ids.get(elegida.getAsInt()))
                .map(ejercicio -> Resultado.seguir(series(ejercicio)))
                .orElseGet(() -> yaNoEsta(estado));
    }

    private Resultado crearEjercicio(Estado estado, String texto) {
        String nombre = texto.replaceAll("\\s+", " ");
        if (nombre.length() > LARGO_MAXIMO_NOMBRE) {
            return Resultado.avisar("Ese nombre es muy largo. Usa uno más corto.", estado);
        }
        List<Long> antes = ejercicioService.listarActivos(null).stream().map(Ejercicio::getId).toList();
        Ejercicio ejercicio = ejercicioService.crear(nombre, estado.numero("grupo"));
        if (antes.contains(ejercicio.getId())) {
            // Regla 10 de gym.md: se usa el que ya existe, que puede ser de otro grupo.
            return Resultado.avisar("Ya lo tenías en " + ejercicio.getGrupoMuscular().getNombre() + ".",
                    series(ejercicio));
        }
        return new Resultado("Ejercicio creado.", series(ejercicio), "ejercicio " + ejercicio.getId());
    }

    private Resultado guardarSeries(Estado estado, String texto, LocalDate hoy) {
        List<String> partes = Arrays.asList(texto.split("[,;]?\\s+"));
        if (!partes.stream().allMatch(parte -> parte.matches(PESO))) {
            return Resultado.avisar("Escribe solo pesos de 0 o más, por ejemplo: 135 135 140", estado);
        }
        long ejercicioId = estado.numero("ejercicio");
        if (buscarActivo(ejercicioId).isEmpty()) {
            return yaNoEsta(estado);
        }
        List<BigDecimal> pesos = partes.stream().map(parte -> new BigDecimal(parte.replace(',', '.'))).toList();
        Long entrenamientoId = entrenamientoService.obtenerOCrear(hoy).entrenamiento().getId();
        String ids = pesos.stream()
                .map(peso -> serieService.crear(entrenamientoId, ejercicioId, peso).getId().toString())
                .collect(Collectors.joining(","));
        return new Resultado("Guardado: " + estado.datos().get("nombre") + " "
                + Textos.enumerar(pesos.stream().map(Textos::peso).toList())
                + " lb. Si te equivocaste, escribe: deshacer",
                ejercicios(estado.numero("grupo")).con("seguir", 1), "series " + hoy + " " + ids);
    }

    /** Lo que ya se borró en la web se salta; no es un error. */
    @Override
    public String deshacer(String datos) {
        String[] partes = datos.split(" ");
        if (partes[0].equals("ejercicio")) {
            buscarActivo(Long.parseLong(partes[1])).ifPresent(ejercicio -> ejercicioService.desactivar(ejercicio.getId()));
            return "Listo, quité el ejercicio que creaste.";
        }
        LocalDate fecha = LocalDate.parse(partes[1]);
        List<Long> guardadas = Arrays.stream(partes[2].split(",")).map(Long::valueOf).toList();
        List<Long> siguenAhi = entrenamientoService.listarHistorial(fecha, fecha).stream()
                .flatMap(entrenamiento -> entrenamiento.series().stream())
                .map(EntrenamientoService.SerieDeEntrenamiento::serieId)
                .filter(guardadas::contains).toList();
        siguenAhi.forEach(serieService::borrar);
        return siguenAhi.isEmpty() ? "Esas series ya no estaban." : "Listo, borré lo último que guardaste.";
    }

    private Resultado yaNoEsta(Estado estado) {
        return Resultado.avisar("Ese ejercicio ya no está en tu lista.", ejercicios(estado.numero("grupo")));
    }

    private Optional<Ejercicio> buscarActivo(long id) {
        return ejercicioService.listarActivos(null).stream()
                .filter(ejercicio -> ejercicio.getId() == id).findFirst();
    }

    private static Estado ejercicios(long grupoId) {
        return new Estado(EJERCICIO).con("grupo", grupoId);
    }

    private static Estado series(Ejercicio ejercicio) {
        return new Estado(SERIES)
                .con("grupo", ejercicio.getGrupoMuscular().getId())
                .con("ejercicio", ejercicio.getId())
                .con("nombre", ejercicio.getNombre());
    }
}
