package io.github.juanjose1809.webpersonal.habitos;

import io.github.juanjose1809.webpersonal.auth.Usuario;
import io.github.juanjose1809.webpersonal.comun.DatosDemo;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.YearMonth;

/** Hábitos inventados de la cuenta demo, en la hoja del mes actual. Aquí nunca van datos reales. */
@Component
class DemoHabitos implements DatosDemo {

    private final HojaDelMesRepository hojaRepository;
    private final HabitoRepository habitoRepository;

    DemoHabitos(HojaDelMesRepository hojaRepository, HabitoRepository habitoRepository) {
        this.hojaRepository = hojaRepository;
        this.habitoRepository = habitoRepository;
    }

    @Override
    public void renovar(Usuario demo, LocalDate hoy) {
        habitoRepository.deleteByHojaUsuarioId(demo.getId());
        hojaRepository.deleteByUsuarioId(demo.getId());
        hojaRepository.flush(); // sin esto se crearía la hoja nueva antes de borrar la vieja

        HojaDelMes hoja = new HojaDelMes(demo, YearMonth.from(hoy));
        hoja.setNotas("Notas de ejemplo: este mes la meta es leer más.");
        hojaRepository.save(hoja);
        diario(hoja, "Tomar agua", 25, hoy.getDayOfMonth(), 6);
        // Estos dos quedan sin marcar hoy, para que Inicio tenga algo que mostrar.
        diario(hoja, "Leer 20 minutos", 20, hoy.getDayOfMonth() - 1, 3);
        diario(hoja, "Caminar", 15, hoy.getDayOfMonth() - 1, 2);
        cumplido(hoja, TipoHabito.SEMANAL, "Limpiar la casa");
        cumplido(hoja, TipoHabito.MENSUAL, "Revisar el presupuesto");
    }

    /** Marca del día 1 a hastaElDia; falla uno de cada cadaCuantos. */
    private void diario(HojaDelMes hoja, String nombre, int meta, int hastaElDia, int cadaCuantos) {
        Habito habito = new Habito(hoja, TipoHabito.DIARIO, nombre, meta);
        for (int dia = 1; dia <= hastaElDia; dia++) {
            habito.marcar(dia, dia % cadaCuantos == 0 ? EstadoMarca.NO_CUMPLIDO : EstadoMarca.CUMPLIDO);
        }
        habitoRepository.save(habito);
    }

    private void cumplido(HojaDelMes hoja, TipoHabito tipo, String nombre) {
        Habito habito = new Habito(hoja, tipo, nombre, null);
        habito.marcar(1, EstadoMarca.CUMPLIDO);
        habitoRepository.save(habito);
    }
}
