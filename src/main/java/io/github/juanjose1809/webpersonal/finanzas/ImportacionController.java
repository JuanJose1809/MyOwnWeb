package io.github.juanjose1809.webpersonal.finanzas;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/finanzas")
public class ImportacionController {

    public record ArchivoRequest(String contenido) {
    }

    public record RevisionRequest(String contenido, ImportacionService.Columnas columnas) {
    }

    public record GuardarRequest(List<ImportacionService.Nuevo> movimientos, BigDecimal saldoBanco) {
    }

    private final ImportacionService importacionService;

    public ImportacionController(ImportacionService importacionService) {
        this.importacionService = importacionService;
    }

    @PostMapping("/importacion/columnas")
    public List<ImportacionService.Columna> columnas(@RequestBody ArchivoRequest solicitud) {
        return importacionService.columnas(solicitud.contenido());
    }

    @PostMapping("/fondos/{id}/importacion/revision")
    public ImportacionService.Revision revisar(@PathVariable Long id, @RequestBody RevisionRequest solicitud) {
        return importacionService.revisar(id, solicitud.contenido(), solicitud.columnas());
    }

    @PostMapping("/fondos/{id}/importacion")
    @ResponseStatus(HttpStatus.CREATED)
    public FinanzasController.FondoResponse guardar(@PathVariable Long id, @RequestBody GuardarRequest solicitud) {
        return FinanzasController.FondoResponse.de(
                importacionService.guardar(id, solicitud.movimientos(), solicitud.saldoBanco()));
    }
}
