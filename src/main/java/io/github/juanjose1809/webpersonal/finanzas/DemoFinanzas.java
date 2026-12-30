package io.github.juanjose1809.webpersonal.finanzas;

import io.github.juanjose1809.webpersonal.auth.Usuario;
import io.github.juanjose1809.webpersonal.comun.DatosDemo;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static io.github.juanjose1809.webpersonal.finanzas.Direccion.ENTRA;
import static io.github.juanjose1809.webpersonal.finanzas.Direccion.SALE;

/** Finanzas inventadas de la cuenta demo. Aquí nunca van datos reales. */
@Component
class DemoFinanzas implements DatosDemo {

    private final FondoRepository fondoRepository;
    private final DeudaRepository deudaRepository;

    DemoFinanzas(FondoRepository fondoRepository, DeudaRepository deudaRepository) {
        this.fondoRepository = fondoRepository;
        this.deudaRepository = deudaRepository;
    }

    @Override
    public void renovar(Usuario demo, LocalDate hoy) {
        fondoRepository.deleteByUsuarioId(demo.getId());
        deudaRepository.deleteByUsuarioId(demo.getId());

        Fondo cuenta = new Fondo(demo, TipoFondo.CUENTA, "Cuenta de ejemplo", pesos(1200000));
        cuenta.mover(hoy.minusDays(35), "Venta de una bicicleta", pesos(350000), ENTRA);
        cuenta.mover(hoy.minusDays(10), "Mercado", pesos(180000), SALE);
        cuenta.mover(hoy.minusDays(1), "Pago de un trabajo", pesos(500000), ENTRA);
        Fondo ahorro = new Fondo(demo, TipoFondo.AHORRO, "Viaje", pesos(800000));
        ahorro.mover(hoy.minusDays(5), "Aporte del mes", pesos(100000), ENTRA);
        Fondo tarjeta = new Fondo(demo, TipoFondo.GASTOS, "Tarjeta de ejemplo", pesos(300000));
        tarjeta.mover(hoy.minusDays(3), "Cena", pesos(90000), ENTRA);
        Fondo inversion = new Fondo(demo, TipoFondo.INVERSIONES, "Fondo de inversión", pesos(2000000));
        fondoRepository.saveAll(List.of(cuenta, ahorro, tarjeta, inversion));

        Deuda deuda = new Deuda(demo, hoy.minusDays(4), pesos(120000), true, List.of("Camila", "Andrés", "Lucía"));
        deuda.setFechaPago(hoy.plusDays(11));
        deuda.getPersonas().getFirst().setPagado(true);
        deudaRepository.save(deuda);
    }

    private static BigDecimal pesos(long valor) {
        return BigDecimal.valueOf(valor);
    }
}
