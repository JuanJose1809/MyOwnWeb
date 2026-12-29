package io.github.juanjose1809.webpersonal.finanzas;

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
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "movimientos")
public class Movimiento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "fondo_id", nullable = false)
    private Fondo fondo;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(nullable = false, length = 500)
    private String concepto;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal monto;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Direccion direccion;

    protected Movimiento() {
    }

    Movimiento(Fondo fondo, LocalDate fecha, String concepto, BigDecimal monto, Direccion direccion) {
        this.fondo = fondo;
        this.fecha = fecha;
        this.concepto = concepto;
        this.monto = monto;
        this.direccion = direccion;
    }

    /** Lo que le suma al saldo; negativo si salió. */
    BigDecimal getEfecto() {
        return direccion == Direccion.ENTRA ? monto : monto.negate();
    }

    public Long getId() {
        return id;
    }

    public Fondo getFondo() {
        return fondo;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public String getConcepto() {
        return concepto;
    }

    public BigDecimal getMonto() {
        return monto;
    }

    public Direccion getDireccion() {
        return direccion;
    }
}
