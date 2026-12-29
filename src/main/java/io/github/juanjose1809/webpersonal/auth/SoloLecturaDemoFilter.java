package io.github.juanjose1809.webpersonal.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * Regla 14 de docs/specs/login.md: la cuenta demo es de solo lectura. Este es
 * el único lugar que lo controla. Bloquea todo lo que no sea lectura, en vez
 * de llevar una lista de endpoints, para que uno nuevo nazca protegido. Por lo
 * mismo, un GET nunca debe modificar datos.
 *
 * No es un @Component a propósito: Spring lo registraría además fuera de la
 * cadena de seguridad, donde todavía no se sabe quién inició sesión.
 */
class SoloLecturaDemoFilter extends OncePerRequestFilter {

    static final String AUTORIDAD_DEMO = "DEMO";

    private static final Set<String> METODOS_DE_LECTURA = Set.of("GET", "HEAD", "OPTIONS");

    private static final RequestMatcher INICIAR_O_CERRAR_SESION = new OrRequestMatcher(
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/auth/login"),
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/auth/logout"));

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain cadena)
            throws ServletException, IOException {
        if (METODOS_DE_LECTURA.contains(request.getMethod())
                || !esSesionDemo()
                || INICIAR_O_CERRAR_SESION.matches(request)) {
            cadena.doFilter(request, response);
            return;
        }
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"mensaje\":\"La cuenta demo es de solo lectura.\"}");
    }

    private static boolean esSesionDemo() {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        return autenticacion != null && autenticacion.getAuthorities().stream()
                .anyMatch(autoridad -> AUTORIDAD_DEMO.equals(autoridad.getAuthority()));
    }
}
