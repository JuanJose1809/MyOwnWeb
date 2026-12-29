package io.github.juanjose1809.webpersonal.comun;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/** "Hoy" y "este mes" son siempre los de Colombia, sin importar dónde corra el servidor. */
@Configuration
public class RelojConfig {

    public static final String ZONA = "America/Bogota";

    @Bean
    public Clock reloj() {
        return Clock.system(ZoneId.of(ZONA));
    }
}
