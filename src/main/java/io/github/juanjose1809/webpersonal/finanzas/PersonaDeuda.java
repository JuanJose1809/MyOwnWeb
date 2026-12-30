package io.github.juanjose1809.webpersonal.finanzas;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import java.util.ArrayList;
import java.util.List;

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

    @OneToMany(mappedBy = "persona", fetch = FetchType.EAGER, cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    @OrderBy("fecha desc, id desc")
    private List<AjusteDeuda> ajustes = new ArrayList<>();

    protected PersonaDeuda() {
    }

    PersonaDeuda(Deuda deuda, String nombre) {
        this.deuda = deuda;
        this.nombre = nombre;
    }

    public void setPagado(boolean pagado) {
        this.pagado = pagado;
    }

    void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public List<AjusteDeuda> getAjustes() {
        return ajustes;
    }

    /** Lo sumado menos lo restado a su parte del reparto. */
    BigDecimal getAjuste() {
        return ajustes.stream().map(AjusteDeuda::getEfecto).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Su parte del reparto con lo que se le haya sumado o restado. */
    public BigDecimal getDebe() {
        return deuda.getPorPersona().add(getAjuste());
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
