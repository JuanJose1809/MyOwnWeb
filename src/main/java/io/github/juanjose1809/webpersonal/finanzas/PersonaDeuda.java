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

    protected PersonaDeuda() {
    }

    PersonaDeuda(Deuda deuda, String nombre) {
        this.deuda = deuda;
        this.nombre = nombre;
    }

    public void setPagado(boolean pagado) {
        this.pagado = pagado;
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
