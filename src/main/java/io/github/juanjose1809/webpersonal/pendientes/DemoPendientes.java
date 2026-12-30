package io.github.juanjose1809.webpersonal.pendientes;

import io.github.juanjose1809.webpersonal.auth.Usuario;
import io.github.juanjose1809.webpersonal.comun.DatosDemo;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

import static io.github.juanjose1809.webpersonal.pendientes.ListaPendientes.COMPRAS;
import static io.github.juanjose1809.webpersonal.pendientes.ListaPendientes.CP;
import static io.github.juanjose1809.webpersonal.pendientes.ListaPendientes.ESTUDIO;
import static io.github.juanjose1809.webpersonal.pendientes.ListaPendientes.INTERES;
import static io.github.juanjose1809.webpersonal.pendientes.ListaPendientes.LP;
import static io.github.juanjose1809.webpersonal.pendientes.ListaPendientes.PROYECTOS;

/** Pendientes inventados de la cuenta demo. Aquí nunca van datos reales. */
@Component
class DemoPendientes implements DatosDemo {

    private final PendienteRepository sinFecha;
    private final PendienteConFechaRepository conFecha;

    DemoPendientes(PendienteRepository sinFecha, PendienteConFechaRepository conFecha) {
        this.sinFecha = sinFecha;
        this.conFecha = conFecha;
    }

    @Override
    public void renovar(Usuario demo, LocalDate hoy) {
        sinFecha.deleteByUsuarioId(demo.getId());
        conFecha.deleteByUsuarioId(demo.getId());

        YearMonth mes = YearMonth.from(hoy);
        estudio(demo, "Curso de fotografía", 40);
        estudio(demo, "Leer un libro de cocina", 70);
        texto(demo, ESTUDIO, "Repasar inglés", mes.minusMonths(1));
        guardar(new Pendiente(demo, INTERES, "Cine", 3, null), null);
        guardar(new Pendiente(demo, INTERES, "Recetas", 2, null), null);
        texto(demo, PROYECTOS, "Huerta", null);
        texto(demo, PROYECTOS, "Álbum", null);
        texto(demo, CP, "Llevar la bicicleta al taller", null);
        texto(demo, CP, "Ordenar el escritorio", mes);
        texto(demo, LP, "Aprender a tocar guitarra", null);
        texto(demo, LP, "Viajar a la costa", null);
        compra(demo, "Lámpara de escritorio", 85000, null);
        compra(demo, "Audífonos", 140000, null);
        compra(demo, "Morral", 120000, mes.minusMonths(1));

        PendienteConFecha hecho = new PendienteConFecha(demo, hoy.minusDays(2), "Devolver libros a la biblioteca", 6);
        hecho.setBorrado(true);
        conFecha.save(hecho);
        conFecha.save(new PendienteConFecha(demo, hoy, "Pagar el internet", 8));
        conFecha.save(new PendienteConFecha(demo, hoy, "Llamar al veterinario", 4));
        conFecha.save(new PendienteConFecha(demo, hoy.plusDays(3), "Entregar el informe del curso", 9));
        conFecha.save(new PendienteConFecha(demo, hoy.plusDays(7), "Cumpleaños de Camila", 5));
    }

    private void texto(Usuario demo, ListaPendientes lista, String texto, YearMonth completado) {
        guardar(new Pendiente(demo, lista, texto, null, null), completado);
    }

    private void estudio(Usuario demo, String texto, int avance) {
        Pendiente pendiente = new Pendiente(demo, ESTUDIO, texto, null, null);
        pendiente.setAvance(avance);
        guardar(pendiente, null);
    }

    private void compra(Usuario demo, String nombre, long precio, YearMonth completado) {
        guardar(new Pendiente(demo, COMPRAS, nombre, null, BigDecimal.valueOf(precio)), completado);
    }

    private void guardar(Pendiente pendiente, YearMonth completado) {
        if (completado != null) {
            pendiente.borrar(completado);
        }
        sinFecha.save(pendiente);
    }
}
