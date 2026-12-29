package io.github.juanjose1809.webpersonal.whatsapp;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/whatsapp")
class ConexionController {

    private final ConfiguracionWhatsapp configuracion;
    private final ConexionService conexionService;

    ConexionController(ConfiguracionWhatsapp configuracion, ConexionService conexionService) {
        this.configuracion = configuracion;
        this.conexionService = conexionService;
    }

    record EstadoConexion(boolean disponible, boolean conectado) {
    }

    @GetMapping("/conexion")
    EstadoConexion estado() {
        return new EstadoConexion(configuracion.activo(), conexionService.conectado());
    }

    @PostMapping("/codigo")
    ResponseEntity<Map<String, Object>> crearCodigo() {
        if (!configuracion.activo()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("mensaje", "El bot todavía no está activado."));
        }
        return conexionService.crearCodigo()
                .map(codigo -> ResponseEntity.status(HttpStatus.CREATED).body(Map.<String, Object>of(
                        "codigo", codigo, "minutos", ConexionService.VIGENCIA.toMinutes())))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Map.of("mensaje", "Tu cuenta ya tiene un WhatsApp conectado.")));
    }

    @DeleteMapping("/conexion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void desconectar() {
        conexionService.desconectar();
    }
}
