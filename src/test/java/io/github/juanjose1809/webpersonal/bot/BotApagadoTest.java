package io.github.juanjose1809.webpersonal.bot;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Sin las claves, como en el PC de JuanJo, la web abre y el bot no existe. */
@SpringBootTest(properties = {"whatsapp.token=", "whatsapp.app-secret=", "telegram.token="})
class BotApagadoTest {

    @Autowired
    private WebApplicationContext contexto;

    @Test
    void sinClavesElWebhookNoAtiende() throws Exception {
        var web = MockMvcBuilders.webAppContextSetup(contexto).apply(SecurityMockMvcConfigurers.springSecurity()).build();
        web.perform(post("/api/whatsapp/webhook").content("{}")
                .header("X-Hub-Signature-256", "sha256=00")).andExpect(status().isNotFound());
        web.perform(get("/api/whatsapp/webhook").param("hub.mode", "subscribe").param("hub.verify_token", "")
                .param("hub.challenge", "1")).andExpect(status().isNotFound());
        web.perform(post("/api/telegram/webhook").content("{}")
                .header("X-Telegram-Bot-Api-Secret-Token", "x")).andExpect(status().isNotFound());
    }
}
