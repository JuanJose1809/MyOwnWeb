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

/** Regla 20: un aumento o un abono en lo que debe una persona. */
@Entity
@Table(name = "deudas_ajustes")
public class AjusteDeuda {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "persona_id", nullable = false)
    private PersonaDeuda persona;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(nullable = false, length = 500)
    private String concepto;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal monto;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Operacion operacion;

    protected AjusteDeuda() {
    }

    AjusteDeuda(PersonaDeuda persona, Operacion operacion) {
        this.persona = persona;
        this.operacion = operacion;
    }

    void cambiar(LocalDate fecha, String concepto, BigDecimal monto) {
        this.fecha = fecha;
        this.concepto = concepto;
        this.monto = monto;
    }

    /** Lo que le suma a la deuda; negativo si es un abono. */
    BigDecimal getEfecto() {
        return operacion == Operacion.SUMAR ? monto : monto.negate();
    }

    public Long getId() {
        return id;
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

    public Operacion getOperacion() {
        return operacion;
    }
}
