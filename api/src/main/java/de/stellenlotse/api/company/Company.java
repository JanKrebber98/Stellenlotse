package de.stellenlotse.api.company;

import java.time.OffsetDateTime;

/** Eine Firma, wie sie die API zurückgibt (entspricht der Tabelle company). */
public record Company(
        long id,
        String name,
        String address,
        String website,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {}
