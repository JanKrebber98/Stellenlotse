package de.stellenlotse.api.webhook;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import de.stellenlotse.api.IntegrationTestBase;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Ende-zu-Ende: Webhook empfangen → speichern → Bewerbung anlegen → im Hintergrund an den
 * Stub weiterleiten. Die Weiterleitung läuft asynchron, deshalb warten die Tests mit
 * {@link #awaitFinalStatus} auf das Ergebnis.
 */
class WebhookApiIntegrationTest extends IntegrationTestBase {

    private final StubMockService stub = StubMockService.instance();

    private static String body(UUID eventId, String company) {
        return """
                {"eventId": "%s", "companyName": "%s", "jobTitle": "Java Developer",
                 "location": "Köln", "channel": "linkedin", "appliedAt": "2026-11-30",
                 "notes": "über das Kontaktformular"}
                """.formatted(eventId, company);
    }

    private ResultActions send(String json, String token) throws Exception {
        var request = post("/webhooks/applications").contentType(MediaType.APPLICATION_JSON).content(json);
        if (token != null) {
            request.header("X-Webhook-Token", token);
        }
        return mockMvc.perform(request);
    }

    private long countEvents() {
        return jdbc.sql("SELECT count(*) FROM webhook_event").query(Long.class).single();
    }

    private long countApplications() {
        return jdbc.sql("SELECT count(*) FROM application").query(Long.class).single();
    }

    /** Wartet (max. 5 s), bis die Weiterleitung abgeschlossen ist, und gibt den Endstatus zurück. */
    private String awaitFinalStatus(UUID eventId) throws InterruptedException {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(5));
        while (Instant.now().isBefore(deadline)) {
            String status = jdbc.sql("SELECT forward_status::text FROM webhook_event WHERE event_id = :id")
                    .param("id", eventId).query(String.class).single();
            if (!status.equals("pending")) {
                return status;
            }
            Thread.sleep(20);
        }
        throw new AssertionError("Weiterleitung von " + eventId + " nach 5 s nicht abgeschlossen");
    }

    private int attempts(UUID eventId) {
        return jdbc.sql("SELECT forward_attempts FROM webhook_event WHERE event_id = :id")
                .param("id", eventId).query(Integer.class).single();
    }

    @Test
    void validWebhookIsStoredCreatesApplicationAndIsForwarded() throws Exception {
        UUID eventId = UUID.randomUUID();
        long applicationsBefore = countApplications();

        send(body(eventId, "Neue Webhook GmbH"), WEBHOOK_TOKEN)
                .andExpect(status().isAccepted())
                .andExpect(header().string("Location", containsString("/webhooks/events/")))
                .andExpect(jsonPath("$.eventId").value(eventId.toString()))
                .andExpect(jsonPath("$.applicationId").isNumber());

        assertThat(awaitFinalStatus(eventId)).isEqualTo("forwarded");
        assertThat(attempts(eventId)).isEqualTo(1);
        assertThat(countApplications()).isEqualTo(applicationsBefore + 1);

        // Neue Firma und Stelle wurden angelegt, Kanal per Name gefunden (Groß/klein egal)
        mockMvc.perform(get("/applications").param("status", "applied"))
                // Nach Firma suchen statt nach Position: Die Daten in test_data.sql sind relativ zu heute
                .andExpect(jsonPath("$[?(@.companyName == 'Neue Webhook GmbH')].jobTitle").value("Java Developer"))
                .andExpect(jsonPath("$[?(@.companyName == 'Neue Webhook GmbH')].appliedAt").value("2026-11-30"));

        assertThat(stub.requests()).hasSize(1);
        assertThat(stub.requests().getFirst().idempotencyKey()).isEqualTo(eventId.toString());
        assertThat(stub.requests().getFirst().body()).contains("Neue Webhook GmbH");
    }

    @Test
    void existingCompanyAndJobAreReused() throws Exception {
        UUID eventId = UUID.randomUUID();
        long companiesBefore = jdbc.sql("SELECT count(*) FROM company").query(Long.class).single();
        long jobsBefore = jdbc.sql("SELECT count(*) FROM job").query(Long.class).single();

        send("""
                {"eventId": "%s", "companyName": "Nordlicht Software GmbH",
                 "jobTitle": "java backend developer", "appliedAt": "2026-11-30"}
                """.formatted(eventId), WEBHOOK_TOKEN)
                .andExpect(status().isAccepted());
        awaitFinalStatus(eventId);

        assertThat(jdbc.sql("SELECT count(*) FROM company").query(Long.class).single()).isEqualTo(companiesBefore);
        assertThat(jdbc.sql("SELECT count(*) FROM job").query(Long.class).single()).isEqualTo(jobsBefore);
    }

    @Test
    void duplicateWebhookIsNotProcessedTwice() throws Exception {
        UUID eventId = UUID.randomUUID();
        send(body(eventId, "Doppel GmbH"), WEBHOOK_TOKEN).andExpect(status().isAccepted());
        awaitFinalStatus(eventId);
        long applications = countApplications();

        send(body(eventId, "Doppel GmbH"), WEBHOOK_TOKEN)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventId").value(eventId.toString()))
                .andExpect(jsonPath("$.forwardStatus").value("forwarded"));

        assertThat(countApplications()).isEqualTo(applications);
        assertThat(countEvents()).isEqualTo(1);
        assertThat(stub.requests()).hasSize(1); // nicht noch einmal weitergeleitet
    }

    @Test
    void missingTokenGives401AndStoresNothing() throws Exception {
        send(body(UUID.randomUUID(), "Firma"), null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
        assertThat(countEvents()).isZero();
    }

    @Test
    void wrongTokenGives401() throws Exception {
        send(body(UUID.randomUUID(), "Firma"), "falsch").andExpect(status().isUnauthorized());
        assertThat(countEvents()).isZero();
    }

    @Test
    void tokenIsCheckedBeforeBody() throws Exception {
        // Ohne Token gibt es 401, nicht 400: Fremde erfahren nichts über das erwartete Format
        send("{kein json", null).andExpect(status().isUnauthorized());
    }

    @Test
    void invalidWebhookGives400WithFieldErrors() throws Exception {
        send("""
                {"eventId": "%s", "companyName": " ", "appliedAt": "2999-01-01"}
                """.formatted(UUID.randomUUID()), WEBHOOK_TOKEN)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors", hasSize(3)))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("appliedAt"))
                .andExpect(jsonPath("$.fieldErrors[1].field").value("companyName"))
                .andExpect(jsonPath("$.fieldErrors[2].field").value("jobTitle"));
        assertThat(countEvents()).isZero();
    }

    @Test
    void invalidJsonOrUuidGives400() throws Exception {
        send("{kein json", WEBHOOK_TOKEN).andExpect(status().isBadRequest());
        send("""
                {"eventId": "keine-uuid", "companyName": "A", "jobTitle": "B", "appliedAt": "2026-11-30"}
                """, WEBHOOK_TOKEN).andExpect(status().isBadRequest());
    }

    @Test
    void unknownChannelGives400AndRollsBackEverything() throws Exception {
        long companiesBefore = jdbc.sql("SELECT count(*) FROM company").query(Long.class).single();

        send("""
                {"eventId": "%s", "companyName": "Gibt es noch nicht GmbH", "jobTitle": "Dev",
                 "channel": "Brieftaube", "appliedAt": "2026-11-30"}
                """.formatted(UUID.randomUUID()), WEBHOOK_TOKEN)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("channel"));

        // Transaktion zurückgerollt: weder Event noch Firma gespeichert, nichts weitergeleitet
        assertThat(countEvents()).isZero();
        assertThat(jdbc.sql("SELECT count(*) FROM company").query(Long.class).single()).isEqualTo(companiesBefore);
        assertThat(stub.requests()).isEmpty();
    }

    @Test
    void temporaryErrorsAreRetried() throws Exception {
        stub.respondWith(503, 503); // dann wieder 201
        UUID eventId = UUID.randomUUID();

        send(body(eventId, "Retry GmbH"), WEBHOOK_TOKEN).andExpect(status().isAccepted());

        assertThat(awaitFinalStatus(eventId)).isEqualTo("forwarded");
        assertThat(attempts(eventId)).isEqualTo(3);
        assertThat(stub.requests()).hasSize(3)
                .allSatisfy(request -> assertThat(request.idempotencyKey()).isEqualTo(eventId.toString()));
    }

    @Test
    void permanentOutageEndsAsFailedAfterAllAttempts() throws Exception {
        stub.alwaysRespondWith(503);
        UUID eventId = UUID.randomUUID();

        send(body(eventId, "Kaputt GmbH"), WEBHOOK_TOKEN).andExpect(status().isAccepted());

        assertThat(awaitFinalStatus(eventId)).isEqualTo("failed");
        assertThat(attempts(eventId)).isEqualTo(4); // 1 Versuch + 3 Wiederholungen
        assertThat(stub.requests()).hasSize(4);

        mockMvc.perform(get("/webhooks/events"))
                .andExpect(jsonPath("$[0].forwardStatus").value("failed"))
                .andExpect(jsonPath("$[0].lastError").value("Mock-Service antwortete mit HTTP 503"));
    }

    @Test
    void clientErrorIsNotRetried() throws Exception {
        stub.respondWith(400);
        UUID eventId = UUID.randomUUID();

        send(body(eventId, "Falsches Format GmbH"), WEBHOOK_TOKEN).andExpect(status().isAccepted());

        assertThat(awaitFinalStatus(eventId)).isEqualTo("failed");
        assertThat(attempts(eventId)).isEqualTo(1);
        assertThat(stub.requests()).hasSize(1);
    }

    @Test
    void applicationIsKeptEvenIfForwardingFails() throws Exception {
        // Die Weiterleitung ist nachgelagert: Scheitert sie, bleibt die Bewerbung trotzdem gespeichert
        stub.alwaysRespondWith(503);
        UUID eventId = UUID.randomUUID();
        long applicationsBefore = countApplications();

        send(body(eventId, "Trotzdem GmbH"), WEBHOOK_TOKEN).andExpect(status().isAccepted());
        awaitFinalStatus(eventId);

        assertThat(countApplications()).isEqualTo(applicationsBefore + 1);
    }

    @Test
    void eventCanBeReadById() throws Exception {
        UUID eventId = UUID.randomUUID();
        String location = send(body(eventId, "Status GmbH"), WEBHOOK_TOKEN)
                .andReturn().getResponse().getHeader("Location");
        awaitFinalStatus(eventId);

        mockMvc.perform(get(location))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventId").value(eventId.toString()))
                .andExpect(jsonPath("$.forwardStatus").value("forwarded"))
                .andExpect(jsonPath("$.forwardedAt").isNotEmpty());
    }

    @Test
    void unknownEventGives404() throws Exception {
        mockMvc.perform(get("/webhooks/events/999")).andExpect(status().isNotFound());
    }

    @Test
    void nonJsonContentTypeGives415() throws Exception {
        mockMvc.perform(post("/webhooks/applications")
                        .header("X-Webhook-Token", WEBHOOK_TOKEN)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .content("companyName=A"))
                .andExpect(status().isUnsupportedMediaType());
    }
}
