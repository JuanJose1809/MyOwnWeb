package io.github.juanjose1809.webpersonal.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final RegistroService registroService;
    private final CodigoInvitacion codigoInvitacion;
    private final LimiteIntentos limiteIntentos;
    private final UsuarioRepository usuarioRepository;
    private final CsrfTokenRepository csrfTokenRepository;

    public AuthController(AuthenticationManager authenticationManager,
                           SecurityContextRepository securityContextRepository,
                           RegistroService registroService,
                           CodigoInvitacion codigoInvitacion,
                           LimiteIntentos limiteIntentos,
                           UsuarioRepository usuarioRepository,
                           CsrfTokenRepository csrfTokenRepository) {
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.registroService = registroService;
        this.codigoInvitacion = codigoInvitacion;
        this.limiteIntentos = limiteIntentos;
        this.usuarioRepository = usuarioRepository;
        this.csrfTokenRepository = csrfTokenRepository;
    }

    @PostMapping("/registro")
    @ResponseStatus(HttpStatus.CREATED)
    public void registro(@RequestBody RegistroRequest solicitud, HttpServletRequest request) {
        limiteIntentos.contar(request);
        codigoInvitacion.comprobar(solicitud.codigoInvitacion());
        limiteIntentos.descontar(request);
        registroService.registrar(solicitud.nombreUsuario(), solicitud.contrasena());
    }

    @PostMapping("/login")
    public ResponseEntity<ErrorResponse> login(@RequestBody LoginRequest solicitud,
                                                HttpServletRequest request,
                                                HttpServletResponse response) {
        // La clave de la demo es pública: no hay nada que adivinar, y así siempre abre.
        boolean limitado = !UsuarioDatosIniciales.USUARIO_DEMO.equals(solicitud.nombreUsuario());
        if (limitado) {
            limiteIntentos.contar(request);
        }

        Authentication autenticacion;
        try {
            autenticacion = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(solicitud.nombreUsuario(), solicitud.contrasena()));
        } catch (AuthenticationException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ErrorResponse("Usuario o contraseña incorrectos."));
        }

        if (limitado) {
            limiteIntentos.descontar(request);
        }

        // Identificador nuevo: si alguien conocía el de antes de entrar, ya no le sirve.
        if (request.getSession(false) != null) {
            request.changeSessionId();
        }
        renovarTokenCsrf(request, response);

        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(autenticacion);
        SecurityContextHolder.setContext(contexto);
        securityContextRepository.saveContext(contexto, request, response);

        return ResponseEntity.ok().build();
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        jakarta.servlet.http.HttpSession sesion = request.getSession(false);
        if (sesion != null) {
            sesion.invalidate();
        }
        SecurityContextHolder.clearContext();
        renovarTokenCsrf(request, response);
        return ResponseEntity.noContent().build();
    }

    /** Regla 19: el token de antes de entrar o de salir deja de servir. */
    private void renovarTokenCsrf(HttpServletRequest request, HttpServletResponse response) {
        csrfTokenRepository.saveToken(csrfTokenRepository.generateToken(request), request, response);
    }

    @GetMapping("/yo")
    public ResponseEntity<UsuarioActualResponse> yo() {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion == null || !autenticacion.isAuthenticated()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return usuarioRepository.findByNombreUsuario(autenticacion.getName())
                .map(usuario -> ResponseEntity.ok(new UsuarioActualResponse(usuario.getNombreUsuario(), usuario.isEsDemo())))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
    }
}
