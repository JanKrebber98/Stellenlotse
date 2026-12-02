package de.stellenlotse.api.lookup;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import de.stellenlotse.api.IntegrationTestBase;
import java.util.List;
import org.junit.jupiter.api.Test;

class LookupApiIntegrationTest extends IntegrationTestBase {

    @Test
    void listsChannelsSortedByName() throws Exception {
        mockMvc.perform(get("/channels"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(7)))
                .andExpect(jsonPath("$[0].name").value("Arbeitsagentur"))
                .andExpect(jsonPath("$[0].id").isNumber());
    }

    @Test
    void listsRoleCategories() throws Exception {
        mockMvc.perform(get("/role-categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)));
    }

    @Test
    void listsStatusesInProcessOrder() throws Exception {
        mockMvc.perform(get("/application-statuses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", is(List.of("planned", "applied", "interview", "rejected", "offer"))));
    }

    @Test
    void unknownPathGives404InErrorFormat() throws Exception {
        mockMvc.perform(get("/gibt-es-nicht"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Unbekannter Pfad."));
    }

    @Test
    void openApiDocumentIsAvailable() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/companies']").exists())
                .andExpect(jsonPath("$.paths['/jobs']").exists());
    }
}
