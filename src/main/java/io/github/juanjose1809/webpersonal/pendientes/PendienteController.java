package io.github.juanjose1809.webpersonal.pendientes;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/pendientes/sin-fecha")
public class PendienteController {

    public record SinFechaResponse(String tituloEstudio, List<PendienteResponse> pendientes) {
    }

    public record AgregarRequest(String texto, Integer numero, BigDecimal precio) {
    }

    public record EditarRequest(String texto, BigDecimal precio) {
    }

    public record TituloRequest(String titulo) {
    }

    private final PendienteService pendienteService;

    public PendienteController(PendienteService pendienteService) {
        this.pendienteService = pendienteService;
    }

    @GetMapping
    public SinFechaResponse listar() {
        return new SinFechaResponse(pendienteService.tituloEstudio(),
                pendienteService.listar().stream().map(PendienteResponse::de).toList());
    }

    @PutMapping("/titulo-estudio")
    public TituloRequest cambiarTitulo(@RequestBody TituloRequest solicitud) {
        return new TituloRequest(pendienteService.cambiarTituloEstudio(solicitud.titulo()));
    }

    @PostMapping("/listas/{lista}")
    @ResponseStatus(HttpStatus.CREATED)
    public PendienteResponse agregar(@PathVariable ListaPendientes lista, @RequestBody AgregarRequest solicitud) {
        return PendienteResponse.de(pendienteService.agregar(
                lista, solicitud.texto(), solicitud.numero(), solicitud.precio()));
    }

    @PutMapping("/{id}")
    public PendienteResponse editar(@PathVariable Long id, @RequestBody EditarRequest solicitud) {
        return PendienteResponse.de(pendienteService.editar(id, solicitud.texto(), solicitud.precio()));
    }

    @PutMapping("/{id}/borrado")
    public PendienteResponse borrar(@PathVariable Long id) {
        return PendienteResponse.de(pendienteService.cambiarBorrado(id, true));
    }

    @DeleteMapping("/{id}/borrado")
    public PendienteResponse quitarBorrado(@PathVariable Long id) {
        return PendienteResponse.de(pendienteService.cambiarBorrado(id, false));
    }

    @PostMapping("/{id}/sumar")
    public PendienteResponse sumar(@PathVariable Long id) {
        return PendienteResponse.de(pendienteService.sumarUno(id));
    }

    @PostMapping("/{id}/restar")
    public PendienteResponse restar(@PathVariable Long id) {
        return PendienteResponse.de(pendienteService.restarUno(id));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id) {
        pendienteService.eliminar(id);
    }
}
