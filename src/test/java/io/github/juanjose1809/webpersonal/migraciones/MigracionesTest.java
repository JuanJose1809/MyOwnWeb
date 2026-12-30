package io.github.juanjose1809.webpersonal.migraciones;

import io.github.juanjose1809.webpersonal.WebPersonalApplication;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Abre la aplicación completa contra bases creadas solo para cada test, para
 * comprobar que Flyway arma una base vacía y adopta una anterior sin perder datos.
 */
@SpringBootTest
class MigracionesTest {

    private static final String[] ADOPTAR = {
            "--spring.flyway.baseline-on-migrate=true", "--spring.flyway.baseline-version=1"};

    @Autowired
    private JdbcTemplate servidor;
    @Autowired
    private Environment entorno;

    private String nombreBase;
    private String url;
    private JdbcTemplate base;

    @BeforeEach
    void crearBase() {
        nombreBase = "migracion_" + System.nanoTime();
        servidor.execute("create database " + nombreBase);
        url = entorno.getRequiredProperty("spring.datasource.url").replaceFirst("/[^/?]+(\\?|$)", "/" + nombreBase + "$1");
        base = new JdbcTemplate(new DriverManagerDataSource(url,
                entorno.getRequiredProperty("spring.datasource.username"),
                entorno.getRequiredProperty("spring.datasource.password")));
    }

    @AfterEach
    void borrarBase() {
        servidor.execute("drop database " + nombreBase + " with (force)");
    }

    @Test
    void unaBaseVaciaQuedaEnLaVersion1() {
        abrirYCerrarAplicacion();

        assertThat(tipoDeLaVersion1()).isEqualTo("SQL");
        assertThat(contar("grupos_musculares")).isEqualTo(6);
        assertThat(contar("usuarios")).isEqualTo(1); // la cuenta demo
    }

    @Test
    void unaBaseConDatosSeAdoptaSinPerderNada() {
        cargarBaseAnterior();
        List<String> datosAntes = datosDeAna();

        abrirYCerrarAplicacion(ADOPTAR);

        assertThat(tipoDeLaVersion1()).isEqualTo("BASELINE");
        assertThat(datosDeAna()).hasSize(2).isEqualTo(datosAntes);
        // Regla 2 de pendientes.md: también las cuentas anteriores reciben los ejemplos.
        assertThat(base.queryForList("select texto from pendientes p join usuarios u on u.id = p.usuario_id "
                + "where u.nombre_usuario = 'ana_inventada' order by p.id", String.class))
                .containsExactly("Semestre 5", "Hábitos Atómicos", "Claude Code");
        // Regla 28: los estudios que ya existían empiezan en 0 %.
        assertThat(base.queryForList("select avance from pendientes p join usuarios u on u.id = p.usuario_id "
                + "where u.nombre_usuario = 'ana_inventada'", Integer.class)).containsExactly(0, 0, 0);

        // Desde la segunda vez abre sin pedir la adopción.
        abrirYCerrarAplicacion();
        assertThat(datosDeAna()).isEqualTo(datosAntes);
    }

    /** V17: lo ya sumado o restado se conserva, y quien no tenía ajuste no recibe movimientos. */
    @Test
    void losAjustesDeDeudasPasanAMovimientosPorElMismoTotal() {
        Flyway.configure().dataSource(base.getDataSource()).target("16").load().migrate();
        base.execute("""
                insert into usuarios (id, nombre_usuario, contrasena_hash, es_demo)
                values (900, 'deudas_inventadas', 'x', false);
                insert into deudas (id, usuario_id, fecha, monto_total, me_incluyo)
                values (900, 900, '2026-12-30', 300000, false);
                insert into deudas_personas (id, deuda_id, nombre, pagado, ajuste)
                values (901, 900, 'A', false, 5000.50), (902, 900, 'B', true, -100000), (903, 900, 'C', false, 0);""");

        abrirYCerrarAplicacion();

        assertThat(base.queryForList("select concat_ws('|', persona_id, concepto, monto, operacion) "
                + "from deudas_ajustes where persona_id >= 900 order by persona_id", String.class))
                .containsExactly("901|Ajuste anterior|5000.50|SUMAR", "902|Ajuste anterior|100000.00|RESTAR");
        assertThat(base.queryForList("select pagado from deudas_personas where deuda_id = 900 order by id",
                Boolean.class)).containsExactly(false, true, false);
    }

    @Test
    void unaBaseConDatosNoSeAdoptaSiNoSePide() {
        cargarBaseAnterior();
        List<String> datosAntes = datosDeAna();

        assertThatThrownBy(this::abrirYCerrarAplicacion)
                .hasStackTraceContaining("Found non-empty schema(s) \"public\" but no schema history table");

        assertThat(datosDeAna()).isEqualTo(datosAntes);
    }

    @Test
    void noAbreSiElEsquemaNoCoincideConElCodigo() {
        cargarBaseAnterior();
        base.execute("alter table series drop column orden");

        assertThatThrownBy(() -> abrirYCerrarAplicacion(ADOPTAR))
                .hasStackTraceContaining("missing column [orden] in table [series]");
    }

    /** Las dos bases deben quedar iguales, para que una migración futura sirva en ambas. */
    @Test
    void laBaseAdoptadaYLaVaciaTienenElMismoEsquema() {
        abrirYCerrarAplicacion();
        List<String> desdeCero = esquema();

        base.execute("drop schema public cascade");
        base.execute("create schema public");
        cargarBaseAnterior();
        abrirYCerrarAplicacion(ADOPTAR); // aplica también las migraciones posteriores a V1

        assertThat(esquema()).isEqualTo(desdeCero);
    }

    private void abrirYCerrarAplicacion(String... opciones) {
        List<String> argumentos = new ArrayList<>(List.of(opciones));
        argumentos.add("--spring.datasource.url=" + url);
        argumentos.add("--spring.datasource.hikari.maximum-pool-size=2");
        new SpringApplicationBuilder(WebPersonalApplication.class)
                .web(WebApplicationType.SERVLET)
                .properties("server.port=0")
                .run(argumentos.toArray(String[]::new))
                .close();
    }

    private void cargarBaseAnterior() {
        new ResourceDatabasePopulator(new ClassPathResource("migraciones/base-anterior-a-flyway.sql"))
                .execute(base.getDataSource());
    }

    private String tipoDeLaVersion1() {
        return base.queryForObject("select type from flyway_schema_history where version = '1'", String.class);
    }

    private long contar(String tabla) {
        return base.queryForObject("select count(*) from " + tabla, Long.class);
    }

    private List<String> datosDeAna() {
        return base.queryForList("""
                select concat_ws('|', u.id, u.contrasena_hash, e.id, e.fecha, ej.id, ej.nombre, s.id, s.peso, s.orden)
                from usuarios u
                join entrenamientos e on e.usuario_id = u.id
                join series s on s.entrenamiento_id = e.id
                join ejercicios ej on ej.id = s.ejercicio_id
                where u.nombre_usuario = 'ana_inventada'
                order by s.id""", String.class);
    }

    /** Columnas y restricciones con su nombre, sin mirar el orden de las columnas. */
    private List<String> esquema() {
        return base.queryForList("""
                select concat_ws(' ', table_name, column_name, data_type, character_maximum_length,
                                 numeric_precision, numeric_scale, is_nullable, identity_generation)
                from information_schema.columns
                where table_schema = 'public' and table_name <> 'flyway_schema_history'
                union all
                select concat_ws(' ', conrelid::regclass, conname, pg_get_constraintdef(oid))
                from pg_constraint
                where connamespace = 'public'::regnamespace and contype in ('p', 'u', 'f')
                  and conrelid::regclass::text <> 'flyway_schema_history'
                order by 1""", String.class);
    }
}
