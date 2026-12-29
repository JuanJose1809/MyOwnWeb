package io.github.juanjose1809.webpersonal.gym;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/gym/series")
public class SerieController {

    private final SerieService serieService;

    public SerieController(SerieService serieService) {
        this.serieService = serieService;
    }

    @PutMapping("/{id}")
    public SerieResponse corregir(@PathVariable Long id, @RequestBody CorregirSerieRequest solicitud) {
        Serie serie = serieService.corregir(id, solicitud.ejercicioId(), solicitud.peso());
        return SerieResponse.de(serie);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void borrar(@PathVariable Long id) {
        serieService.borrar(id);
    }
}
