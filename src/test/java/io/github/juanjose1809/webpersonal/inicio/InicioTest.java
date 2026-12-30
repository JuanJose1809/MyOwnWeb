package io.github.juanjose1809.webpersonal.inicio;

import io.github.juanjose1809.webpersonal.comun.PruebaConCuentas;
import io.github.juanjose1809.webpersonal.comun.RenovadorDeDemo;
import io.github.juanjose1809.webpersonal.finanzas.Direccion;
import io.github.juanjose1809.webpersonal.finanzas.FinanzasService;
import io.github.juanjose1809.webpersonal.finanzas.Fondo;
import io.github.juanjose1809.webpersonal.finanzas.TipoFondo;
import io.github.juanjose1809.webpersonal.habitos.EstadoMarca;
import io.github.juanjose1809.webpersonal.habitos.Habito;
import io.github.juanjose1809.webpersonal.habitos.HabitoService;
import io.github.juanjose1809.webpersonal.habitos.TipoHabito;
import io.github.juanjose1809.webpersonal.pendientes.CalendarioService;
import io.github.juanjose1809.webpersonal.pendientes.ListaPendientes;
import io.github.juanjose1809.webpersonal.pendientes.Pendiente;
import io.github.juanjose1809.webpersonal.pendientes.PendienteConFecha;
import io.github.juanjose1809.webpersonal.pendientes.PendienteService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;

/** Reglas de docs/specs/inicio.md. */
class InicioTest extends PruebaConCuentas {

    private static final String INICIO = "/api/inicio";
    private static final ZoneId COLOMBIA = ZoneId.of("America/Bogota");
    private static final LocalDate HOY = LocalDate.of(2026, 12, 29);
    private static final YearMonth DICIEMBRE = YearMonth.of(2026, 12);

    @Autowired
    private HabitoService habitoService;
    @Autowired
    private CalendarioService calendarioService;
    @Autowired
    private PendienteService pendienteService;
    @Autowired
    private FinanzasService finanzasService;
    @Autowired
    private RenovadorDeDemo renovadorDeDemo;

    /** Regla 5: hoy y el séptimo día entran, el octavo no; en cada día va primero lo más urgente. */
    @Test
    @WithMockUser(ANA)
    void cercanoEsDeHoyASieteDias() {
        calendarioService.agregar(HOY.plusDays(8), "En ocho días", 10);
        calendarioService.agregar(HOY.plusDays(7), "En siete días", 1);
        calendarioService.agregar(HOY, "Hoy", 3);
        calendarioService.agregar(HOY, "Hoy urgente", 9);

        InicioService.Inicio inicio = verEl29();

        assertThat(inicio.cercanos()).extracting(PendienteConFecha::getConcepto)
                .containsExactly("Hoy urgente", "Hoy", "En siete días");
        assertThat(inicio.atrasados()).isEmpty();
    }

    /** Regla 6. */
    @Test
    @WithMockUser(ANA)
    void loPasadoSinTacharSaleComoAtrasadoYLoTachadoNoSale() {
        calendarioService.agregar(HOY.minusDays(1), "De ayer", 5);
        calendarioService.agregar(HOY.minusYears(1), "De hace un año", 5);
        tachar(calendarioService.agregar(HOY.minusDays(1), "Hecho ayer", 5));
        tachar(calendarioService.agregar(HOY, "Hecho hoy", 5));

        InicioService.Inicio inicio = verEl29();

        assertThat(inicio.atrasados()).extracting(PendienteConFecha::getConcepto)
                .containsExactly("De hace un año", "De ayer");
        assertThat(inicio.cercanos()).isEmpty();
    }

    /** Regla 7. */
    @Test
    @WithMockUser(ANA)
    void porMarcarSonLosDiariosConLaCasillaDeHoyVacia() {
        marcar(diario("Cumplido hoy"), 29, EstadoMarca.CUMPLIDO);
        marcar(diario("No cumplido hoy"), 29, EstadoMarca.NO_CUMPLIDO);
        marcar(diario("Solo ayer"), 28, EstadoMarca.CUMPLIDO);
        habitoService.agregar(DICIEMBRE, TipoHabito.SEMANAL, "Semanal", null);
        habitoService.agregar(DICIEMBRE, TipoHabito.MENSUAL, "Mensual", null);

        InicioService.HabitosDeHoy habitos = verEl29().habitos();

        assertThat(habitos.porMarcar()).extracting(Habito::getNombre).containsExactly("Solo ayer");
        assertThat(habitos.totalDiarios()).isEqualTo(3);
        assertThat(habitos.guardada()).isTrue();
    }

    /** Regla 10: leer muestra los del mes anterior, pero no crea la hoja. */
    @Test
    @WithMockUser(ANA)
    void unMesSinHojaMuestraLosHabitosDelAnteriorSinCrearla() {
        marcar(diario("Leer"), 2, EstadoMarca.CUMPLIDO);

        InicioService.HabitosDeHoy habitos = verEn("2027-01-02T12:00:00Z").habitos();

        assertThat(habitos.guardada()).isFalse();
        assertThat(habitos.porMarcar()).extracting(Habito::getNombre).containsExactly("Leer");
        assertThat(habitoService.ver(YearMonth.of(2027, 1)).guardada()).isFalse();
    }

    /** Regla 8: solo Compras y Deudas, sin lo tachado. */
    @Test
    @WithMockUser(ANA)
    void losPagosSonLasComprasSinTacharConSuTotal() {
        pendienteService.agregar(ListaPendientes.COMPRAS, "Lámpara", null, new BigDecimal("85000"));
        pendienteService.agregar(ListaPendientes.COMPRAS, "Audífonos", null, new BigDecimal("140000"));
        Pendiente pagado = pendienteService.agregar(ListaPendientes.COMPRAS, "Morral", null, BigDecimal.TEN);
        pendienteService.cambiarBorrado(pagado.getId(), true);
        pendienteService.agregar(ListaPendientes.CP, "No es un pago", null, null);

        InicioService.Inicio inicio = verEl29();

        assertThat(inicio.pagos()).extracting(Pendiente::getTexto).containsExactly("Lámpara", "Audífonos");
        assertThat(inicio.totalPagos()).isEqualByComparingTo("225000");
    }

    /** Reglas 11 y 12: solo la lista CP, sin lo tachado. */
    @Test
    @WithMockUser(ANA)
    void cortoPlazoSonLosDeCPSinTachar() {
        pendienteService.agregar(ListaPendientes.CP, "Llamar", null, null);
        Pendiente hecho = pendienteService.agregar(ListaPendientes.CP, "Hecho", null, null);
        pendienteService.cambiarBorrado(hecho.getId(), true);
        pendienteService.agregar(ListaPendientes.CP, "Ordenar", null, null);
        pendienteService.agregar(ListaPendientes.LP, "De largo plazo", null, null);

        assertThat(verEl29().cortoPlazo()).extracting(Pendiente::getTexto).containsExactly("Llamar", "Ordenar");
    }

    /** Regla 13: cada fondo con su saldo, ya con sus movimientos. */
    @Test
    @WithMockUser(ANA)
    void elResumenTraeLosFondosConSuSaldo() {
        Fondo cuenta = finanzasService.crearFondo(TipoFondo.CUENTA, "Banco", new BigDecimal("1000000"));
        finanzasService.crearFondo(TipoFondo.GASTOS, "Tarjeta", new BigDecimal("300000"));
        finanzasService.crearMovimiento(cuenta.getId(), HOY, "Mercado", new BigDecimal("200000"), Direccion.SALE);

        InicioService.Inicio inicio = verEl29();

        assertThat(inicio.fondos()).extracting(Fondo::getNombre).containsExactly("Banco", "Tarjeta");
        assertThat(inicio.fondos().getFirst().getSaldo()).isEqualByComparingTo("800000");
    }

    /** Regla 4: 1 de enero en UTC, pero todavía 31 de diciembre en Colombia. */
    @Test
    @WithMockUser(ANA)
    void hoyEsElDiaDeColombia() {
        assertThat(verEn("2027-01-01T03:00:00Z").hoy()).isEqualTo(LocalDate.of(2026, 12, 31));
    }

    /** Regla 2, por HTTP. Tachar en el módulo se refleja en Inicio. */
    @Test
    void cadaCuentaVeSoloLoSuyo() throws Exception {
        LocalDate hoy = LocalDate.now(COLOMBIA);
        String conFecha = "/api/pendientes/con-fecha";
        long id = bien(ANA, POST, conFecha, "{\"fecha\":\"" + hoy + "\",\"concepto\":\"De Ana\",\"urgencia\":5}")
                .get("id").asLong();
        bien(ANA, POST, conFecha, "{\"fecha\":\"" + hoy.minusDays(1)
                + "\",\"concepto\":\"Vieja de Ana\",\"urgencia\":5}");
        bien(ANA, POST, "/api/pendientes/sin-fecha/listas/COMPRAS", "{\"texto\":\"De Ana\",\"precio\":1000}");
        bien(ANA, POST, "/api/pendientes/sin-fecha/listas/CP", "{\"texto\":\"CP de Ana\"}");
        bien(ANA, POST, "/api/finanzas/fondos", "{\"tipo\":\"CUENTA\",\"nombre\":\"De Ana\",\"cantidad\":5000}");
        bien(ANA, POST, "/api/habitos/meses/" + YearMonth.from(hoy) + "/habitos",
                "{\"tipo\":\"DIARIO\",\"nombre\":\"De Ana\"}");

        JsonNode deAna = leer(ANA, INICIO);
        assertThat(deAna.get("hoy").asString()).isEqualTo(hoy.toString());
        assertThat(deAna.get("cercanos").get(0).get("concepto").asString()).isEqualTo("De Ana");
        assertThat(deAna.get("atrasados").size()).isEqualTo(1);
        assertThat(deAna.get("pagos").get("total").asDouble()).isEqualTo(1000);
        assertThat(deAna.get("habitos").get("casilla").asInt()).isEqualTo(hoy.getDayOfMonth());
        assertThat(deAna.get("habitos").get("porMarcar").get(0).get("nombre").asString()).isEqualTo("De Ana");
        assertThat(deAna.get("fondos").get(0).get("tipo").asString()).isEqualTo("CUENTA");
        assertThat(deAna.get("fondos").get(0).get("saldo").asDouble()).isEqualTo(5000);
        assertThat(deAna.get("cortoPlazo").get(0).get("texto").asString()).isEqualTo("CP de Ana");

        JsonNode deBeto = leer(BETO, INICIO);
        assertThat(deBeto.get("cercanos").isEmpty()).isTrue();
        assertThat(deBeto.get("atrasados").isEmpty()).isTrue();
        assertThat(deBeto.get("pagos").get("lista").isEmpty()).isTrue();
        assertThat(deBeto.get("fondos").isEmpty()).isTrue();
        assertThat(deBeto.get("cortoPlazo").isEmpty()).isTrue();
        assertThat(deBeto.get("habitos").get("porMarcar").isEmpty()).isTrue();

        bien(ANA, PUT, conFecha + "/" + id + "/borrado", "");
        assertThat(leer(ANA, INICIO).get("cercanos").isEmpty()).isTrue();
    }

    /** Regla 2: la demo tiene algo en cada cuadro, para que un reclutador vea la pantalla llena. */
    @Test
    void laDemoTieneAlgoEnCadaCuadroYSoloLee() throws Exception {
        renovadorDeDemo.renovar();

        JsonNode demo = laDemoSoloLee(INICIO);
        assertThat(demo.get("habitos").get("porMarcar").isEmpty()).isFalse();
        assertThat(demo.get("cercanos").isEmpty()).isFalse();
        assertThat(demo.get("fondos").isEmpty()).isFalse();
        assertThat(demo.get("cortoPlazo").isEmpty()).isFalse();
        assertThat(demo.get("pagos").get("lista").isEmpty()).isFalse();
    }

    private InicioService.Inicio verEl29() {
        return verEn("2026-12-29T12:00:00Z");
    }

    private InicioService.Inicio verEn(String instante) {
        return new InicioService(habitoService, calendarioService, pendienteService, finanzasService,
                Clock.fixed(Instant.parse(instante), COLOMBIA)).ver();
    }

    private Habito diario(String nombre) {
        return habitoService.agregar(DICIEMBRE, TipoHabito.DIARIO, nombre, null);
    }

    private void marcar(Habito habito, int dia, EstadoMarca estado) {
        habitoService.marcar(habito.getId(), dia, estado);
    }

    private void tachar(PendienteConFecha pendiente) {
        calendarioService.cambiarBorrado(pendiente.getId(), true);
    }
}
