package de.stellenlotse.api.application;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Eine Bewerbung, wie sie die API zurückgibt. Enthält zusätzlich Stellentitel,
 * Firma und Kontaktname, damit das Frontend keine weiteren Anfragen braucht.
 */
public record Application(
        long id,
        long jobId,
        String jobTitle,
        long companyId,
        String companyName,
        Long contactId,
        String contactName,
        LocalDate appliedAt,
        ApplicationStatus status,
        LocalDate responseAt,
        String notes,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {}
