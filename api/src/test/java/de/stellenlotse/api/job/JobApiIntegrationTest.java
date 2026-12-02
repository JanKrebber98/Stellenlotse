package de.stellenlotse.api.job;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import de.stellenlotse.api.IntegrationTestBase;
import org.junit.jupiter.api.Test;

/**
 * Testdaten aus db/test_data.sql: 16 Stellen. Genau eine hat keine Bewerbung:
 * "Anwendungsentwickler Java" (Elbtal, Kanal Arbeitsagentur).
 * Kanal Arbeitsagentur: 2 Stellen. Kategorie Data Engineer: 2 Stellen (Essen und Köln).
 */
class JobApiIntegrationTest extends IntegrationTestBase {

    @Test
    void firstPageWithDefaults() throws Exception {
        mockMvc.perform(get("/jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(16)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalItems").value(16))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    void pagingSplitsResults() throws Exception {
        mockMvc.perform(get("/jobs").param("size", "5").param("page", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.totalItems").value(16))
                .andExpect(jsonPath("$.totalPages").value(4));
    }

    @Test
    void searchIsCaseInsensitiveInTitleAndCompany() throws Exception {
        // "java" steht in 5 Titeln; "wolkenwerk" nur im Firmennamen
        mockMvc.perform(get("/jobs").param("query", "JAVA"))
                .andExpect(jsonPath("$.totalItems").value(5));
        mockMvc.perform(get("/jobs").param("query", "wolkenwerk"))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].title").value("Data Engineer (Python)"));
    }

    @Test
    void wildcardsInSearchAreTakenLiterally() throws Exception {
        // Ohne Maskierung würde "%" alle 16 Stellen finden
        mockMvc.perform(get("/jobs").param("query", "%"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(0));
    }

    @Test
    void filtersCanBeCombined() throws Exception {
        mockMvc.perform(get("/jobs")
                        .param("location", "köln")
                        .param("roleCategoryId", String.valueOf(roleCategoryId("Data Engineer"))))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].companyName").value("Wolkenwerk GmbH"));
    }

    @Test
    void filtersByChannel() throws Exception {
        mockMvc.perform(get("/jobs").param("channelId", String.valueOf(channelId("Arbeitsagentur"))))
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.items[*].channel", everyItem(is("Arbeitsagentur"))));
    }

    @Test
    void notAppliedFindsJobsWithoutApplication() throws Exception {
        mockMvc.perform(get("/jobs").param("notApplied", "true"))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].title").value("Anwendungsentwickler Java"))
                .andExpect(jsonPath("$.items[0].applicationCount").value(0));
    }

    @Test
    void invalidPagingGives400WithFieldErrors() throws Exception {
        mockMvc.perform(get("/jobs").param("size", "500").param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors", hasSize(2)));
    }

    @Test
    void getsOneJob() throws Exception {
        mockMvc.perform(get("/jobs/{id}", jobId("Elbtal IT Services GmbH", "Anwendungsentwickler Java")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.referenceNumber").value("10000-1200000002-S"))
                .andExpect(jsonPath("$.channel").value("Arbeitsagentur"));
    }

    @Test
    void unknownJobGives404() throws Exception {
        mockMvc.perform(get("/jobs/999")).andExpect(status().isNotFound());
    }
}
