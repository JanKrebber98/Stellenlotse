package de.stellenlotse.api.webhook;

import com.fasterxml.jackson.annotation.JsonValue;

/** Entspricht dem ENUM forward_status in der Datenbank. */
public enum ForwardStatus {
    PENDING,
    FORWARDED,
    FAILED;

    @JsonValue
    public String value() {
        return name().toLowerCase();
    }

    public static ForwardStatus fromValue(String value) {
        return valueOf(value.toUpperCase());
    }
}
