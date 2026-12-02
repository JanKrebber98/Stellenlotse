package de.stellenlotse.api.webhook;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Inhalt eines Webhooks "Bewerbung abgeschickt", z. B. von einem Formular.
 *
 * <pre>
 * {
 *   "eventId": "2b6f0c1e-...",       vom Absender vergeben, für die Idempotenz
 *   "companyName": "Neue Firma GmbH",
 *   "jobTitle": "Java Developer",
 *   "location": "Köln",
 *   "channel": "LinkedIn",
 *   "appliedAt": "2026-12-02",
 *   "notes": "über das Kontaktformular"
 * }
 * </pre>
 */
public record WebhookApplicationRequest(
        @NotNull(message = "ist Pflicht")
        UUID eventId,

        @NotBlank(message = "ist Pflicht")
        @Size(max = 200, message = "darf höchstens 200 Zeichen lang sein")
        String companyName,

        @NotBlank(message = "ist Pflicht")
        @Size(max = 300, message = "darf höchstens 300 Zeichen lang sein")
        String jobTitle,

        @Size(max = 200, message = "darf höchstens 200 Zeichen lang sein")
        String location,

        /** Name eines vorhandenen Kanals, z. B. "LinkedIn" (optional). */
        @Size(max = 100, message = "darf höchstens 100 Zeichen lang sein")
        String channel,

        @NotNull(message = "ist Pflicht")
        @PastOrPresent(message = "darf nicht in der Zukunft liegen")
        LocalDate appliedAt,

        @Size(max = 2000, message = "darf höchstens 2000 Zeichen lang sein")
        String notes) {}
