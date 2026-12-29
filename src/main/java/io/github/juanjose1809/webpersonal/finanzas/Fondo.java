package io.github.juanjose1809.webpersonal.finanzas;

import io.github.juanjose1809.webpersonal.auth.Usuario;
import io.github.juanjose1809.webpersonal.comun.Validar;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "fondos")
public class Fondo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoFondo tipo;

    @Column(nullable = false, length = 500)
    private String nombre;

    @Column(name = "monto_inicial", nullable = false, precision = 14, scale = 2)
    private BigDecimal montoInicial;

    /** SUBSELECT trae los movimientos de todos los fondos en una sola consulta. */
    @OneToMany(mappedBy = "fondo", fetch = FetchType.EAGER, cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    @OrderBy("fecha desc, id")
    private List<Movimiento> movimientos = new ArrayList<>();

    protected Fondo() {
    }

    public Fondo(Usuario usuario, TipoFondo tipo, String nombre, BigDecimal montoInicial) {
        this.usuario = usuario;
        this.tipo = tipo;
        this.nombre = nombre;
        this.montoInicial = montoInicial;
    }

    public Movimiento mover(LocalDate fecha, String concepto, BigDecimal monto, Direccion direccion) {
        Movimiento movimiento = new Movimiento(this, fecha, concepto, monto, direccion);
        movimientos.add(movimiento);
        return movimiento;
    }

    /** Lo que se puso al crearlo, más lo que entró, menos lo que salió. */
    public BigDecimal getSaldo() {
        return movimientos.stream().map(Movimiento::getEfecto).reduce(montoInicial, BigDecimal::add);
    }

    /** Cambia la cantidad inicial, y no los movimientos, para que el saldo quede en ese valor. */
    void cuadrarSaldo(BigDecimal saldo) {
        montoInicial = Validar.dinero(montoInicial.add(saldo.subtract(getSaldo())), "La cantidad inicial");
    }

    public Long getId() {
        return id;
    }

    public TipoFondo getTipo() {
        return tipo;
    }

    public String getNombre() {
        return nombre;
    }

    public List<Movimiento> getMovimientos() {
        return movimientos;
    }
}
