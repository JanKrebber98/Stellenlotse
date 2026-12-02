package de.stellenlotse.api.common;

/**
 * Der Request verweist auf eine id, die es nicht gibt (z. B. jobId 999) → HTTP 400.
 * Bewusst nicht 404: Die angefragte URL existiert, nur der Inhalt des Requests ist falsch.
 */
public class InvalidReferenceException extends RuntimeException {

    private final String field;

    public InvalidReferenceException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
