package de.stellenlotse.api.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import de.stellenlotse.api.IntegrationTestBase;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** POST /applications/manual: Bewerbung samt Firma und Stelle anlegen. */
class ManualApplicationIntegrationTest extends IntegrationTestBase {

    private static final String NORDLICHT = "Nordlicht Software GmbH";
    private static final String JAVA_JOB = "Java Backend Developer";

    private ResultActions create(String json) throws Exception {
        return mockMvc.perform(post("/applications/manual").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private long count(String table) {
        return jdbc.sql("SELECT count(*) FROM " + table).query(Long.class).single();
    }

    @Test
    void createsCompanyJobAndApplication() throws Exception {
        long expectedId = nextId("application");

        create("""
                {"companyName": " Neue Firma GmbH ", "jobTitle": "Junior Developer", "location": "Köln",
                 "channelId": %d, "url": "https://example.com/stelle/1",
                 "status": "applied", "appliedAt": "2026-12-01", "notes": "Initiativ"}
                """.formatted(channelId("LinkedIn")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/applications/" + expectedId)))
                .andExpect(jsonPath("$.companyName").value("Neue Firma GmbH"))
                .andExpect(jsonPath("$.jobTitle").value("Junior Developer"))
                .andExpect(jsonPath("$.status").value("applied"))
                .andExpect(jsonPath("$.appliedAt").value("2026-12-01"))
                .andExpect(jsonPath("$.notes").value("Initiativ"));

        mockMvc.perform(get("/jobs/{id}", jobId("Neue Firma GmbH", "Junior Developer")))
                .andExpect(jsonPath("$.location").value("Köln"))
                .andExpect(jsonPath("$.channel").value("LinkedIn"))
                .andExpect(jsonPath("$.url").value("https://example.com/stelle/1"))
                .andExpect(jsonPath("$.applicationCount").value(1));
    }

    @Test
    void onlyCompanyTitleAndStatusAreRequired() throws Exception {
        create("""
                {"companyName": "Neue Firma GmbH", "jobTitle": "Junior Developer", "location": " ", "url": "",
                 "status": "planned"}
                """).andExpect(status().isCreated());

        mockMvc.perform(get("/jobs/{id}", jobId("Neue Firma GmbH", "Junior Developer")))
                .andExpect(jsonPath("$.location").isEmpty())
                .andExpect(jsonPath("$.url").isEmpty());
    }

    @Test
    void reusesExistingJobAndOnlyFillsEmptyFields() throws Exception {
        long existing = jobId(NORDLICHT, JAVA_JOB);
        jdbc.sql("UPDATE job SET location = 'Hamburg', url = NULL WHERE id = :id").param("id", existing).update();
        long companies = count("company");
        long jobs = count("job");

        create("""
                {"companyName": "%s", "jobTitle": "java backend developer", "location": "hamburg",
                 "url": "https://example.com/neu", "status": "planned"}
                """.formatted(NORDLICHT))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.jobId").value(existing));

        assertThat(count("company")).isEqualTo(companies);
        assertThat(count("job")).isEqualTo(jobs);
        mockMvc.perform(get("/jobs/{id}", existing))
                .andExpect(jsonPath("$.location").value("Hamburg"))
                .andExpect(jsonPath("$.url").value("https://example.com/neu"));
    }

    @Test
    void sameTitleInOtherCityIsNewJob() throws Exception {
        jdbc.sql("UPDATE job SET location = 'Hamburg' WHERE id = :id").param("id", jobId(NORDLICHT, JAVA_JOB)).update();
        long jobs = count("job");

        create("""
                {"companyName": "%s", "jobTitle": "%s", "location": "Bremen", "status": "planned"}
                """.formatted(NORDLICHT, JAVA_JOB)).andExpect(status().isCreated());

        assertThat(count("job")).isEqualTo(jobs + 1);
    }

    @Test
    void missingRequiredFieldsGive400() throws Exception {
        create("{\"companyName\": \" \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field", is(List.of("companyName", "jobTitle", "status"))));
    }

    @Test
    void dateRulesApplyAndNothingIsSaved() throws Exception {
        long companies = count("company");

        create("""
                {"companyName": "Neue Firma GmbH", "jobTitle": "Junior Developer", "status": "applied"}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("appliedAt"));

        assertThat(count("company")).isEqualTo(companies);
    }

    @Test
    void rejectsUrlThatIsNotHttp() throws Exception {
        create("""
                {"companyName": "Neue Firma GmbH", "jobTitle": "Junior Developer", "status": "planned",
                 "url": "javascript:alert(1)"}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("url"));
    }

    @Test
    void unknownChannelGives400() throws Exception {
        create("""
                {"companyName": "Neue Firma GmbH", "jobTitle": "Junior Developer", "status": "planned",
                 "channelId": 999}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("channelId"));
    }
}
