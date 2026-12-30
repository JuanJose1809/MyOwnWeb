package io.github.juanjose1809.webpersonal.bot;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/{canal:whatsapp|telegram}")
class ConexionController {

    private final ConfiguracionWhatsapp whatsapp;
    private final InicioTelegram telegram;
    private final ConexionService conexionService;

    ConexionController(ConfiguracionWhatsapp whatsapp, InicioTelegram telegram, ConexionService conexionService) {
        this.whatsapp = whatsapp;
        this.telegram = telegram;
        this.conexionService = conexionService;
    }

    /** aviso dice por qué no se puede conectar, o es null si el bot está listo. */
    record EstadoConexion(boolean disponible, boolean conectado, String aviso) {
    }

    @GetMapping("/conexion")
    EstadoConexion estado(@PathVariable String canal) {
        String aviso = aviso(leer(canal));
        return new EstadoConexion(aviso == null, conexionService.conectado(leer(canal)), aviso);
    }

    @PostMapping("/codigo")
    ResponseEntity<Map<String, Object>> crearCodigo(@PathVariable("canal") String nombre) {
        Canal canal = leer(nombre);
        String aviso = aviso(canal);
        if (aviso != null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("mensaje", aviso));
        }
        return conexionService.crearCodigo(canal)
                .map(codigo -> ResponseEntity.status(HttpStatus.CREATED).body(respuesta(canal, codigo)))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Map.of("mensaje", "Tu cuenta ya tiene un " + canal.nombre + " conectado.")));
    }

    @DeleteMapping("/conexion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void desconectar(@PathVariable String canal) {
        conexionService.desconectar(leer(canal));
    }

    private Map<String, Object> respuesta(Canal canal, String codigo) {
        Map<String, Object> datos = new HashMap<>(Map.of(
                "codigo", codigo, "minutos", ConexionService.VIGENCIA.toMinutes()));
        if (canal == Canal.TELEGRAM) {
            datos.put("bot", "@" + telegram.nombreBot());
            datos.put("enlace", "https://t.me/" + telegram.nombreBot() + "?start=" + codigo);
        }
        return datos;
    }

    private String aviso(Canal canal) {
        if (canal == Canal.TELEGRAM) {
            return telegram.aviso();
        }
        return whatsapp.activo() ? null : "El bot todavía no está activado.";
    }

    private static Canal leer(String canal) {
        return Canal.valueOf(canal.toUpperCase(Locale.ROOT));
    }
}
