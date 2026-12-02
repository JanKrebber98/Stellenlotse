package de.stellenlotse.api.application;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;

/**
 * Entspricht dem ENUM application_status in der Datenbank.
 * Im JSON und in der DB klein geschrieben ("applied"), in Java nach Konvention groß.
 */
public enum ApplicationStatus {
    PLANNED,
    APPLIED,
    INTERVIEW,
    REJECTED,
    OFFER;

    /** Wert, wie er im JSON und in der Datenbank steht. */
    @JsonValue
    public String value() {
        return name().toLowerCase();
    }

    /** Liest "applied" aus JSON, Query-Parametern oder der Datenbank. */
    @JsonCreator
    public static ApplicationStatus fromValue(String value) {
        return Arrays.stream(values())
                .filter(status -> status.value().equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unbekannter Status: " + value));
    }
}
