package io.github.juanjose1809.webpersonal;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Reglas 1 y 2 de docs/specs/portafolio.md: la página vive en /portafolio y la
 * raíz lleva allí. Hace falta porque Spring solo abre por su cuenta el
 * index.html de la raíz, no el de una carpeta. /privacidad funciona igual.
 */
@Configuration
public class PortafolioRutas implements WebMvcConfigurer {

    @Override
    public void addViewControllers(ViewControllerRegistry registro) {
        registro.addViewController("/portafolio").setViewName("forward:/portafolio/index.html");
        registro.addRedirectViewController("/", "/portafolio");
        registro.addRedirectViewController("/portafolio/", "/portafolio");
        registro.addViewController("/privacidad").setViewName("forward:/privacidad/index.html");
    }
}
