package io.github.juanjose1809.webpersonal.pendientes;

import java.math.BigDecimal;

/** mesCompletado va como "2026-12", o vacío si sigue pendiente. */
public record PendienteResponse(Long id, ListaPendientes lista, String texto, Integer numero, Integer avance,
                                BigDecimal precio, boolean borrado, String mesCompletado) {

    static PendienteResponse de(Pendiente pendiente) {
        return new PendienteResponse(pendiente.getId(), pendiente.getLista(), pendiente.getTexto(),
                pendiente.getNumero(), pendiente.getAvance(), pendiente.getPrecio(), pendiente.isBorrado(),
                pendiente.isBorrado() ? pendiente.getMesCompletado().toString() : null);
    }
}
