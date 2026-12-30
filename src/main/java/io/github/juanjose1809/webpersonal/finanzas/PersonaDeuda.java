package io.github.juanjose1809.webpersonal.finanzas;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "deudas_personas")
public class PersonaDeuda {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "deuda_id", nullable = false)
    private Deuda deuda;

    @Column(nullable = false, length = 500)
    private String nombre;

    @Column(nullable = false)
    private boolean pagado;

    /** Regla 19: lo sumado menos lo restado a su parte del reparto. */
    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal ajuste = BigDecimal.ZERO;

    protected PersonaDeuda() {
    }

    PersonaDeuda(Deuda deuda, String nombre) {
        this.deuda = deuda;
        this.nombre = nombre;
    }

    public void setPagado(boolean pagado) {
        this.pagado = pagado;
    }

    void setAjuste(BigDecimal ajuste) {
        this.ajuste = ajuste;
    }

    public BigDecimal getAjuste() {
        return ajuste;
    }

    /** Su parte del reparto con lo que se le haya sumado o restado. */
    public BigDecimal getDebe() {
        return deuda.getPorPersona().add(ajuste);
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public boolean isPagado() {
        return pagado;
    }
}
