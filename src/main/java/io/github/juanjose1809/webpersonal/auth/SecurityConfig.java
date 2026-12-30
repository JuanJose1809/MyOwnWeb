package io.github.juanjose1809.webpersonal.auth;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Parte pública (portafolio, demo, login, registro) vs. privada (todo lo
 * demás, incluido gym) de docs/specs/login.md. El login/registro son
 * endpoints JSON propios (AuthController), no el formLogin por defecto de
 * Spring Security, por eso no se configura aquí.
 *
 * Regla 19: el token CSRF va en la cookie XSRF-TOKEN, que las páginas leen y
 * devuelven en el encabezado X-XSRF-TOKEN (static/auth/csrf.js). Otra web puede
 * hacer que el navegador envíe la cookie, pero no puede leerla para copiarla.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String[] WEBHOOKS_DEL_BOT = {"/api/whatsapp/webhook", "/api/telegram/webhook"};

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuracion) throws Exception {
        return configuracion.getAuthenticationManager();
    }

    @Bean
    public CsrfTokenRepository csrfTokenRepository() {
        CookieCsrfTokenRepository repositorio = CookieCsrfTokenRepository.withHttpOnlyFalse();
        repositorio.setCookieCustomizer(cookie -> cookie.sameSite("Lax"));
        return repositorio;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, SecurityContextRepository securityContextRepository,
                                           CsrfTokenRepository csrfTokenRepository) throws Exception {
        http
                .csrf(csrf -> csrf.spa().csrfTokenRepository(csrfTokenRepository)
                        // Los llaman Meta y Telegram, no un navegador: su firma o secreto reemplaza al token.
                        .ignoringRequestMatchers(WEBHOOKS_DEL_BOT))
                .securityContext(sc -> sc.securityContextRepository(securityContextRepository))
                .addFilterBefore(new SoloLecturaDemoFilter(), AuthorizationFilter.class)
                .authorizeHttpRequests(auth -> auth
                        // La página interna /error no pide sesión: si la pidiera, un 401
                        // de la API terminaría convertido en una redirección al login.
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/", "/portafolio", "/portafolio/**").permitAll()
                        .requestMatchers("/privacidad", "/privacidad/**").permitAll()
                        .requestMatchers("/auth/**", "/api/auth/**").permitAll()
                        .requestMatchers(WEBHOOKS_DEL_BOT).permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) -> {
                            if (request.getRequestURI().startsWith("/api/")) {
                                response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
                            } else {
                                response.sendRedirect("/auth/login.html");
                            }
                        })
                        .accessDeniedHandler((request, response, denegado) -> {
                            if (denegado instanceof CsrfException) {
                                responderPaginaVencida(response);
                            } else {
                                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                            }
                        }));
        return http.build();
    }

    private static void responderPaginaVencida(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"mensaje\":\"La página venció. Recárgala e intenta de nuevo.\"}");
    }
}
