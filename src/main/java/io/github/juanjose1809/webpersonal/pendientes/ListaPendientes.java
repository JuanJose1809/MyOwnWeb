package io.github.juanjose1809.webpersonal.pendientes;

/** Los cuadros de la vista sin fecha. */
public enum ListaPendientes {
    ESTUDIO, INTERES, PROYECTOS, CP, LP, COMPRAS;

    /** Regla 9: solo Interés lleva título más un número. */
    public boolean llevaNumero() {
        return this == INTERES;
    }

    /** Regla 28: cada estudio lleva un porcentaje de avance. */
    public boolean llevaAvance() {
        return this == ESTUDIO;
    }

    /** Regla 5: cada compra lleva nombre y precio aproximado. */
    public boolean llevaPrecio() {
        return this == COMPRAS;
    }
}
