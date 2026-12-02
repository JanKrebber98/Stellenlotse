package de.stellenlotse.api.job;

import java.time.OffsetDateTime;

/** Eine gefundene Stelle mit Firma, Kanal, Kategorie und Anzahl der Bewerbungen darauf. */
public record Job(
        long id,
        String title,
        long companyId,
        String companyName,
        String location,
        String channel,
        String roleCategory,
        String url,
        String referenceNumber,
        int applicationCount,
        OffsetDateTime createdAt) {}
