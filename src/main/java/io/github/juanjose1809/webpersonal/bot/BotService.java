package io.github.juanjose1809.webpersonal.bot;

import io.github.juanjose1809.webpersonal.auth.Usuario;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lleva la conversación: a quién pertenece, en qué paso va, el menú y las
 * órdenes que sirven en cualquier parte (0, menú, deshacer).
 */
@Service
class BotService {

    private static final Logger registro = LoggerFactory.getLogger(BotService.class);
    static final Duration PAUSA_MAXIMA = Duration.ofMinutes(30);

    private static final ZoneId ZONA_COLOMBIA = ZoneId.of("America/Bogota");
    private static final Pattern CONECTAR = Pattern.compile("conectar\\s+([a-z0-9]{8})", Pattern.CASE_INSENSITIVE);
    /** Meta reintenta hasta 7 días, más que Telegram; después ya no hace falta recordar el mensaje. */
    private static final Duration MEMORIA_DE_MENSAJES = Duration.ofDays(8);

    private final List<ApartadoBot> apartados;
    private final ConexionBotRepository conexiones;
    private final ConexionService conexionService;
    private final UserDetailsService usuarios;
    private final JdbcClient base;
    private final ObjectMapper json;

    BotService(List<ApartadoBot> apartados, ConexionBotRepository conexiones, ConexionService conexionService,
               UserDetailsService usuarios, JdbcClient base, ObjectMapper json) {
        this.apartados = apartados;
        this.conexiones = conexiones;
        this.conexionService = conexionService;
        this.usuarios = usuarios;
        this.base = base;
        this.json = json;
    }

    /**
     * Devuelve la respuesta, o vacío si no hay que contestar. Todo va en una
     * transacción: si algo falla, no quedan series a medias ni cambia el paso.
     */
    @Transactional
    public Optional<String> atender(MensajeEntrante mensaje) {
        Optional<ConexionBot> conexion = conexiones.bloquear(mensaje.canal(), mensaje.personaId());
        if (conexion.isEmpty()) {
            return conectar(mensaje);
        }
        if (!esNuevo(mensaje.id())) {
            return Optional.empty();
        }
        if (mensaje.texto() == null) {
            return Optional.of("Solo entiendo texto.");
        }
        return Optional.of(comoUsuario(conexion.get().getUsuario(), () -> conversar(conexion.get(), mensaje)));
    }

    /**
     * Después de un fallo: deja el mensaje como visto, para que un reintento de
     * Meta no lo registre cuando la persona ya lo haya escrito otra vez. Dice si
     * hay que avisarle a alguien.
     */
    @Transactional
    public boolean descartar(MensajeEntrante mensaje) {
        return conexiones.existsByCanalAndPersonaId(mensaje.canal(), mensaje.personaId()) && esNuevo(mensaje.id());
    }

    /** Regla 21: a alguien sin registrar solo se le contesta si trae un código válido. */
    private Optional<String> conectar(MensajeEntrante mensaje) {
        Matcher orden = CONECTAR.matcher(mensaje.texto() == null ? "" : mensaje.texto().strip());
        if (!orden.matches()) {
            registro.info("Sin respuesta: la persona no está conectada y el mensaje no es \"conectar\" con un código");
            return Optional.empty();
        }
        Optional<ConexionBot> nueva =
                conexionService.conectar(mensaje.canal(), mensaje.personaId(), orden.group(1), mensaje.enviadoEn());
        registro.info(nueva.isPresent() ? "Persona conectada a una cuenta"
                : "Sin respuesta: el código no existe, ya se usó o venció");
        return nueva.map(conexion -> {
            esNuevo(mensaje.id());
            return "Listo, este " + mensaje.canal().nombre + " quedó conectado a la cuenta " + conexion.getUsuario().getNombreUsuario()
                    + ".\n\n" + menu().texto();
        });
    }

    private String conversar(ConexionBot conexion, MensajeEntrante mensaje) {
        Instant ahora = mensaje.enviadoEn();
        LocalDate hoy = ahora.atZone(ZONA_COLOMBIA).toLocalDate();
        String texto = mensaje.texto().strip();
        String orden = Textos.normalizar(texto);
        boolean vencida = Duration.between(conexion.getUltimoMensaje(), ahora).compareTo(PAUSA_MAXIMA) > 0;
        Estado estado = vencida ? Estado.MENU
                : new Estado(conexion.getPaso(), json.readValue(conexion.getDatos(), new TypeReference<Map<String, String>>() { }));
        String deshacer = vencida ? null : conexion.getDeshacer();

        Resultado resultado;
        if (vencida || orden.equals("menu") || CONECTAR.matcher(texto).matches()) {
            // Un código repetido no es un dato: sin esto, podría quedar guardado como un pendiente.
            resultado = Resultado.seguir(Estado.MENU);
        } else if (orden.equals("deshacer")) {
            resultado = Resultado.avisar(deshacer(deshacer), estado);
            deshacer = null;
        } else if (estado.paso().equals(Estado.MENU.paso())) {
            resultado = elegirApartado(orden);
        } else if (orden.equals("0") || orden.equals("volver")) {
            resultado = Resultado.seguir(apartado(estado.apartado()).volver(estado));
        } else {
            ApartadoBot apartado = apartado(estado.apartado());
            resultado = apartado.responder(estado, texto, hoy);
            if (resultado.deshacer() != null) {
                deshacer = apartado.clave() + " " + resultado.deshacer();
            }
        }

        Pantalla pantalla = mostrar(resultado.siguiente(), hoy);
        conexion.actualizar(pantalla.estado().paso(), json.writeValueAsString(pantalla.estado().datos()), deshacer, ahora);
        return resultado.aviso() == null ? pantalla.texto() : resultado.aviso() + "\n\n" + pantalla.texto();
    }

    /** En el menú, un saludo o cualquier palabra lo muestra; solo un número equivocado se corrige. */
    private Resultado elegirApartado(String texto) {
        OptionalInt elegida = Textos.opcion(texto, apartados.size());
        if (elegida.isPresent()) {
            return Resultado.seguir(apartados.get(elegida.getAsInt()).inicio());
        }
        boolean numeroEquivocado = texto.matches("[0-9]+") && !texto.equals("0");
        return Resultado.avisar(numeroEquivocado ? Textos.ELIGE_DE_LA_LISTA : null, Estado.MENU);
    }

    private String deshacer(String guardado) {
        if (guardado == null) {
            return "No hay nada para deshacer.";
        }
        String[] partes = guardado.split(" ", 2);
        return apartado(partes[0]).deshacer(partes[1]);
    }

    private Pantalla mostrar(Estado estado, LocalDate hoy) {
        return estado.paso().equals(Estado.MENU.paso()) ? menu() : apartado(estado.apartado()).mostrar(estado, hoy);
    }

    private Pantalla menu() {
        return new Pantalla(("¿Qué quieres registrar?\n"
                + Textos.lista(apartados.stream().map(ApartadoBot::nombre).toList())).strip(), Estado.MENU);
    }

    private ApartadoBot apartado(String clave) {
        return apartados.stream().filter(apartado -> apartado.clave().equals(clave)).findFirst().orElseThrow();
    }

    /** Falso si ese mensaje ya se atendió. Si llega repetido a la vez, el segundo espera al primero. */
    private boolean esNuevo(String mensajeId) {
        Instant ahora = Instant.now();
        base.sql("delete from whatsapp_mensajes where recibido_en < ?")
                .param(Timestamp.from(ahora.minus(MEMORIA_DE_MENSAJES))).update();
        return base.sql("insert into whatsapp_mensajes (id, recibido_en) values (?, ?) on conflict do nothing")
                .param(mensajeId).param(Timestamp.from(ahora)).update() == 1;
    }

    /**
     * Los servicios preguntan quién es el usuario de la sesión. Aquí no hay
     * sesión web, así que se usa la cuenta conectada, solo
     * mientras se atiende el mensaje.
     */
    private String comoUsuario(Usuario usuario, Supplier<String> tarea) {
        SecurityContext anterior = SecurityContextHolder.getContext();
        UserDetails cuenta = usuarios.loadUserByUsername(usuario.getNombreUsuario());
        SecurityContext propio = SecurityContextHolder.createEmptyContext();
        propio.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                cuenta.getUsername(), null, cuenta.getAuthorities()));
        SecurityContextHolder.setContext(propio);
        try {
            return tarea.get();
        } finally {
            SecurityContextHolder.setContext(anterior);
        }
    }
}
