package de.stellenlotse.api.application;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import de.stellenlotse.api.IntegrationTestBase;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Testdaten aus db/test_data.sql: 16 Bewerbungen, davon 5 mit Status "applied" und 2 "planned".
 * "Anna Beispiel" ist Kontakt bei Nordlicht, "Tom Muster" bei Rheinwerk.
 */
class ApplicationApiIntegrationTest extends IntegrationTestBase {

    private long nordlichtJavaJob() {
        return jobId("Nordlicht Software GmbH", "Java Backend Developer");
    }

    @Test
    void listsAllApplications() throws Exception {
        mockMvc.perform(get("/applications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(16)))
                // geplante ohne Datum stehen oben
                .andExpect(jsonPath("$[0].status").value("planned"))
                .andExpect(jsonPath("$[0].appliedAt").isEmpty());
    }

    @Test
    void filtersByStatus() throws Exception {
        mockMvc.perform(get("/applications").param("status", "applied"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[*].status", everyItem(is("applied"))));
    }

    @Test
    void unknownStatusFilterGives400() throws Exception {
        mockMvc.perform(get("/applications").param("status", "unbekannt"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("status"));
    }

    @Test
    void createsPlannedApplicationWithoutDate() throws Exception {
        long jobId = jobId("Elbtal IT Services GmbH", "Anwendungsentwickler Java");
        long expectedId = nextId("application");

        mockMvc.perform(post("/applications").contentType(MediaType.APPLICATION_JSON).content("""
                        {"jobId": %d, "status": "planned", "notes": "Anschreiben vorbereiten"}
                        """.formatted(jobId)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/applications/" + expectedId)))
                .andExpect(jsonPath("$.jobTitle").value("Anwendungsentwickler Java"))
                .andExpect(jsonPath("$.companyName").value("Elbtal IT Services GmbH"))
                .andExpect(jsonPath("$.status").value("planned"))
                .andExpect(jsonPath("$.appliedAt").isEmpty());
    }

    @Test
    void createsApplicationWithContactAndDates() throws Exception {
        mockMvc.perform(post("/applications").contentType(MediaType.APPLICATION_JSON).content("""
                        {"jobId": %d, "contactId": %d, "appliedAt": "2026-11-02",
                         "status": "interview", "responseAt": "2026-11-10"}
                        """.formatted(nordlichtJavaJob(), contactId("Anna Beispiel"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contactName").value("Anna Beispiel"))
                .andExpect(jsonPath("$.appliedAt").value("2026-11-02"))
                .andExpect(jsonPath("$.responseAt").value("2026-11-10"));
    }

    @Test
    void appliedWithoutDateGives400OnField() throws Exception {
        mockMvc.perform(post("/applications").contentType(MediaType.APPLICATION_JSON).content("""
                        {"jobId": %d, "status": "applied"}
                        """.formatted(nordlichtJavaJob())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors", hasSize(1)))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("appliedAt"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("ist Pflicht, außer bei Status planned"));
    }

    @Test
    void responseBeforeApplicationGives400() throws Exception {
        mockMvc.perform(post("/applications").contentType(MediaType.APPLICATION_JSON).content("""
                        {"jobId": %d, "status": "rejected", "appliedAt": "2026-11-10", "responseAt": "2026-11-01"}
                        """.formatted(nordlichtJavaJob())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("responseAt"));
    }

    @Test
    void missingRequiredFieldsGive400() throws Exception {
        mockMvc.perform(post("/applications").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field", is(List.of("jobId", "status"))));
    }

    @Test
    void invalidStatusValueGives400() throws Exception {
        mockMvc.perform(post("/applications").contentType(MediaType.APPLICATION_JSON).content("""
                        {"jobId": %d, "status": "eingeladen", "appliedAt": "2026-11-02"}
                        """.formatted(nordlichtJavaJob())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownJobGives400() throws Exception {
        mockMvc.perform(post("/applications").contentType(MediaType.APPLICATION_JSON).content("""
                        {"jobId": 999, "status": "planned"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("jobId"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("Stelle 999 existiert nicht"));
    }

    @Test
    void contactOfOtherCompanyGives400() throws Exception {
        // Tom Muster gehört zu Rheinwerk, die Stelle zu Nordlicht
        mockMvc.perform(post("/applications").contentType(MediaType.APPLICATION_JSON).content("""
                        {"jobId": %d, "contactId": %d, "status": "planned"}
                        """.formatted(nordlichtJavaJob(), contactId("Tom Muster"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("contactId"));
    }

    @Test
    void updatesStatusOfApplication() throws Exception {
        // Kiesel & Partner: bisher Status applied
        String company = "Kiesel & Partner IT GmbH";
        String title = "Frontend Developer (React/Vue)";

        mockMvc.perform(put("/applications/{id}", applicationId(company, title))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                        {"jobId": %d, "appliedAt": "2026-11-01", "status": "interview", "responseAt": "2026-11-20"}
                        """.formatted(jobId(company, title))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("interview"))
                .andExpect(jsonPath("$.responseAt").value("2026-11-20"))
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());
    }

    @Test
    void updatingUnknownApplicationGives404() throws Exception {
        mockMvc.perform(put("/applications/999").contentType(MediaType.APPLICATION_JSON).content("""
                        {"jobId": %d, "status": "planned"}
                        """.formatted(nordlichtJavaJob())))
                .andExpect(status().isNotFound());
    }

    @Test
    void deletesApplication() throws Exception {
        long id = applicationId("Wolkenwerk GmbH", "Data Engineer (Python)");

        mockMvc.perform(delete("/applications/{id}", id)).andExpect(status().isNoContent());
        mockMvc.perform(get("/applications/{id}", id)).andExpect(status().isNotFound());
        mockMvc.perform(delete("/applications/{id}", id)).andExpect(status().isNotFound());
    }
}
