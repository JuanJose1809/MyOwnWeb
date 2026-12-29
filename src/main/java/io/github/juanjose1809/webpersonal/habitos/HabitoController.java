package io.github.juanjose1809.webpersonal.habitos;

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

import java.time.YearMonth;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/habitos")
public class HabitoController {

    public record HabitoResponse(Long id, TipoHabito tipo, String nombre, Integer meta, int total,
                                 Map<Integer, EstadoMarca> marcas) {

        static HabitoResponse de(Habito habito) {
            return new HabitoResponse(habito.getId(), habito.getTipo(), habito.getNombre(), habito.getMeta(),
                    habito.getTotal(), habito.getMarcas());
        }
    }

    public record HojaResponse(String mes, boolean guardada, String notas, List<HabitoResponse> habitos) {

        static HojaResponse de(HabitoService.Hoja hoja) {
            return new HojaResponse(hoja.mes().toString(), hoja.guardada(), hoja.notas(),
                    hoja.habitos().stream().map(HabitoResponse::de).toList());
        }
    }

    public record AgregarRequest(TipoHabito tipo, String nombre, Integer meta) {
    }

    public record NombreRequest(String nombre) {
    }

    public record MetaRequest(Integer meta) {
    }

    public record MarcaRequest(EstadoMarca estado) {
    }

    public record NotasRequest(String notas) {
    }

    private final HabitoService habitoService;

    public HabitoController(HabitoService habitoService) {
        this.habitoService = habitoService;
    }

    @GetMapping("/meses/{mes}")
    public HojaResponse ver(@PathVariable YearMonth mes) {
        return HojaResponse.de(habitoService.ver(mes));
    }

    @PostMapping("/meses/{mes}")
    public HojaResponse abrir(@PathVariable YearMonth mes) {
        return HojaResponse.de(habitoService.abrir(mes));
    }

    @PutMapping("/meses/{mes}/notas")
    public HojaResponse cambiarNotas(@PathVariable YearMonth mes, @RequestBody NotasRequest solicitud) {
        return HojaResponse.de(habitoService.cambiarNotas(mes, solicitud.notas()));
    }

    @PostMapping("/meses/{mes}/habitos")
    @ResponseStatus(HttpStatus.CREATED)
    public HabitoResponse agregar(@PathVariable YearMonth mes, @RequestBody AgregarRequest solicitud) {
        return HabitoResponse.de(habitoService.agregar(mes, solicitud.tipo(), solicitud.nombre(), solicitud.meta()));
    }

    @PutMapping("/{id}/marcas/{casilla}")
    public HabitoResponse marcar(@PathVariable Long id, @PathVariable int casilla,
                                 @RequestBody MarcaRequest solicitud) {
        return HabitoResponse.de(habitoService.marcar(id, casilla, solicitud.estado()));
    }

    @PutMapping("/{id}/nombre")
    public HabitoResponse cambiarNombre(@PathVariable Long id, @RequestBody NombreRequest solicitud) {
        return HabitoResponse.de(habitoService.cambiarNombre(id, solicitud.nombre()));
    }

    @PutMapping("/{id}/meta")
    public HabitoResponse cambiarMeta(@PathVariable Long id, @RequestBody MetaRequest solicitud) {
        return HabitoResponse.de(habitoService.cambiarMeta(id, solicitud.meta()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id) {
        habitoService.eliminar(id);
    }
}
