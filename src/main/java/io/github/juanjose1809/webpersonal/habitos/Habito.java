package io.github.juanjose1809.webpersonal.habitos;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

import java.util.Map;
import java.util.TreeMap;

@Entity
@Table(name = "habitos")
public class Habito {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "hoja_id", nullable = false)
    private HojaDelMes hoja;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoHabito tipo;

    @Column(nullable = false, length = 500)
    private String nombre;

    private Integer meta;

    /** SUBSELECT trae las marcas de todos los hábitos de la hoja en una sola consulta. */
    @ElementCollection(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @CollectionTable(name = "habitos_marcas", joinColumns = @JoinColumn(name = "habito_id"))
    @MapKeyColumn(name = "casilla")
    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private Map<Integer, EstadoMarca> marcas = new TreeMap<>();

    protected Habito() {
    }

    public Habito(HojaDelMes hoja, TipoHabito tipo, String nombre, Integer meta) {
        this.hoja = hoja;
        this.tipo = tipo;
        this.nombre = nombre;
        this.meta = meta;
    }

    public void marcar(int casilla, EstadoMarca estado) {
        if (estado == EstadoMarca.VACIO) {
            marcas.remove(casilla);
        } else {
            marcas.put(casilla, estado);
        }
    }

    public EstadoMarca estadoDe(int casilla) {
        return marcas.getOrDefault(casilla, EstadoMarca.VACIO);
    }

    /** Regla 5: solo los cumplidos suman. */
    public int getTotal() {
        return (int) marcas.values().stream().filter(estado -> estado == EstadoMarca.CUMPLIDO).count();
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public void setMeta(Integer meta) {
        this.meta = meta;
    }

    public Long getId() {
        return id;
    }

    public HojaDelMes getHoja() {
        return hoja;
    }

    public TipoHabito getTipo() {
        return tipo;
    }

    public String getNombre() {
        return nombre;
    }

    public Integer getMeta() {
        return meta;
    }

    public Map<Integer, EstadoMarca> getMarcas() {
        return marcas;
    }
}
