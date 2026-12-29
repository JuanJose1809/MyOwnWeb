package io.github.juanjose1809.webpersonal.pendientes;

/** Los cuadros de la vista sin fecha. */
public enum ListaPendientes {
    ESTUDIO, INTERES, PROYECTOS, CP, LP, COMPRAS;

    /** Regla 9: Interés y Proyectos llevan título más un número. */
    public boolean llevaNumero() {
        return this == INTERES || this == PROYECTOS;
    }

    /** Regla 5: cada compra lleva nombre y precio aproximado. */
    public boolean llevaPrecio() {
        return this == COMPRAS;
    }
}
