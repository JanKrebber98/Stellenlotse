package de.stellenlotse.api.company;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import de.stellenlotse.api.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Testdaten aus db/test_data.sql: 14 Firmen. "Nordlicht Software GmbH" hat 2 Stellen und
 * einen Kontakt, "Altstadt Labs GmbH" hat weder Stellen noch Kontakte.
 */
class CompanyApiIntegrationTest extends IntegrationTestBase {

    @Test
    void listsAllCompaniesSortedByName() throws Exception {
        mockMvc.perform(get("/companies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(14)))
                .andExpect(jsonPath("$[0].name").value("Altstadt Labs GmbH"));
    }

    @Test
    void getsOneCompany() throws Exception {
        mockMvc.perform(get("/companies/{id}", companyId("Nordlicht Software GmbH")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Nordlicht Software GmbH"))
                .andExpect(jsonPath("$.address").value("Köln"));
    }

    @Test
    void unknownCompanyGives404InErrorFormat() throws Exception {
        mockMvc.perform(get("/companies/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Firma mit id 999 existiert nicht."))
                .andExpect(jsonPath("$.path").value("/companies/999"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors", hasSize(0)));
    }

    @Test
    void idThatIsNotANumberGives400() throws Exception {
        mockMvc.perform(get("/companies/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("id"));
    }

    @Test
    void createsCompanyWith201AndLocation() throws Exception {
        long expectedId = nextId("company");

        mockMvc.perform(post("/companies").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "Neue Firma GmbH", "address": "Bonn", "website": "https://neu.example"}
                        """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/companies/" + expectedId)))
                .andExpect(jsonPath("$.id").value(expectedId))
                .andExpect(jsonPath("$.name").value("Neue Firma GmbH"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());
    }

    @Test
    void emptyStringsAreStoredAsNull() throws Exception {
        mockMvc.perform(post("/companies").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "Ohne Details GmbH", "address": " ", "website": ""}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.address").isEmpty())
                .andExpect(jsonPath("$.website").isEmpty());
    }

    @Test
    void invalidCompanyGives400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/companies").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "  ", "website": "neu.example"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors", hasSize(2)))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("name"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("ist Pflicht"))
                .andExpect(jsonPath("$.fieldErrors[1].field").value("website"));
    }

    @Test
    void duplicateNameGives409() throws Exception {
        mockMvc.perform(post("/companies").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "Nordlicht Software GmbH"}
                        """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", startsWith("Eine Firma mit dem Namen")));
    }

    @Test
    void invalidJsonGives400() throws Exception {
        mockMvc.perform(post("/companies").contentType(MediaType.APPLICATION_JSON).content("{kein json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void updatesCompany() throws Exception {
        mockMvc.perform(put("/companies/{id}", companyId("Altstadt Labs GmbH"))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "Altstadt Labs AG", "address": "Krefeld"}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Altstadt Labs AG"))
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());
    }

    @Test
    void updatingToExistingNameGives409() throws Exception {
        mockMvc.perform(put("/companies/{id}", companyId("Altstadt Labs GmbH"))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "Nordlicht Software GmbH"}
                        """))
                .andExpect(status().isConflict());
    }

    @Test
    void updatingUnknownCompanyGives404() throws Exception {
        mockMvc.perform(put("/companies/999").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "Egal GmbH"}
                        """))
                .andExpect(status().isNotFound());
    }

    @Test
    void deletesCompanyWithoutJobs() throws Exception {
        long id = companyId("Altstadt Labs GmbH");

        mockMvc.perform(delete("/companies/{id}", id)).andExpect(status().isNoContent());
        mockMvc.perform(get("/companies/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void deletingCompanyWithJobsGives409() throws Exception {
        long id = companyId("Nordlicht Software GmbH");

        mockMvc.perform(delete("/companies/{id}", id))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Firma " + id + " kann nicht gelöscht werden: Es gibt noch 2 Stelle(n) und 1 Kontakt(e)."));
    }

    @Test
    void wrongContentTypeGives415() throws Exception {
        mockMvc.perform(post("/companies").contentType(MediaType.TEXT_PLAIN).content("Neue Firma"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415));
    }

    @Test
    void wrongHttpMethodGives405InErrorFormat() throws Exception {
        mockMvc.perform(delete("/companies"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405));
    }
}
