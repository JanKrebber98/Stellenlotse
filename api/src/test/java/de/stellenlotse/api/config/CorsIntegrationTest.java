package de.stellenlotse.api.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import de.stellenlotse.api.IntegrationTestBase;
import org.junit.jupiter.api.Test;

/**
 * Prüft die CORS-Freigabe so, wie der Browser fragt: Vor PUT/DELETE schickt er einen
 * "Preflight" (OPTIONS) mit Origin und gewünschter Methode und wertet die Antwort aus.
 */
class CorsIntegrationTest extends IntegrationTestBase {

    private static final String FRONTEND = "http://localhost:5500";

    @Test
    void preflightFromFrontendIsAllowed() throws Exception {
        mockMvc.perform(options("/applications/1")
                        .header("Origin", FRONTEND)
                        .header("Access-Control-Request-Method", "PUT")
                        .header("Access-Control-Request-Headers", "Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", FRONTEND))
                .andExpect(header().string("Access-Control-Allow-Methods", "GET,POST,PUT,DELETE"));
    }

    @Test
    void simpleRequestGetsAllowOriginHeader() throws Exception {
        mockMvc.perform(get("/channels").header("Origin", FRONTEND))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", FRONTEND))
                .andExpect(header().string("Access-Control-Expose-Headers", "Location"));
    }

    @Test
    void foreignOriginIsRejected() throws Exception {
        mockMvc.perform(options("/applications/1")
                        .header("Origin", "https://boese-seite.example")
                        .header("Access-Control-Request-Method", "DELETE"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    void requestsWithoutOriginAreUnaffected() throws Exception {
        // z. B. curl oder Server-zu-Server: kein Origin, kein CORS
        mockMvc.perform(get("/channels"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }
}
