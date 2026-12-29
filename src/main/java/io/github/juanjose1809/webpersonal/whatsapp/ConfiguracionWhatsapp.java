package io.github.juanjose1809.webpersonal.whatsapp;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.stream.Stream;

/** Las claves llegan por variables de entorno. Si falta alguna, el bot queda apagado y la web sigue igual. */
@Component
class ConfiguracionWhatsapp {

    final String token;
    final String appSecret;
    final String verifyToken;
    final String phoneNumberId;
    final String apiUrl;

    ConfiguracionWhatsapp(@Value("${whatsapp.token}") String token,
                          @Value("${whatsapp.app-secret}") String appSecret,
                          @Value("${whatsapp.verify-token}") String verifyToken,
                          @Value("${whatsapp.phone-number-id}") String phoneNumberId,
                          @Value("${whatsapp.api-url}") String apiUrl) {
        this.token = token.strip();
        this.appSecret = appSecret.strip();
        this.verifyToken = verifyToken.strip();
        this.phoneNumberId = phoneNumberId.strip();
        this.apiUrl = apiUrl.strip();
    }

    boolean activo() {
        return Stream.of(token, appSecret, verifyToken, phoneNumberId).noneMatch(String::isEmpty);
    }
}
