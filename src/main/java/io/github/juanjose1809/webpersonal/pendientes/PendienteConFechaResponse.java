package io.github.juanjose1809.webpersonal.pendientes;

import java.time.LocalDate;

public record PendienteConFechaResponse(Long id, LocalDate fecha, String concepto, int urgencia, boolean borrado) {

    static PendienteConFechaResponse de(PendienteConFecha pendiente) {
        return new PendienteConFechaResponse(pendiente.getId(), pendiente.getFecha(), pendiente.getConcepto(),
                pendiente.getUrgencia(), pendiente.isBorrado());
    }
}
