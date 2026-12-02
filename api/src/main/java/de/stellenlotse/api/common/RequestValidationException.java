package de.stellenlotse.api.common;

import de.stellenlotse.api.error.ApiError;
import java.util.List;

/**
 * Request ist ungültig (kein JSON oder Validierung fehlgeschlagen) → HTTP 400.
 * Für Stellen, an denen nicht @Valid, sondern der Code selbst prüft (Webhook-Empfang).
 */
public class RequestValidationException extends RuntimeException {

    private final List<ApiError.FieldError> fieldErrors;

    public RequestValidationException(String message, List<ApiError.FieldError> fieldErrors) {
        super(message);
        this.fieldErrors = List.copyOf(fieldErrors);
    }

    public List<ApiError.FieldError> getFieldErrors() {
        return fieldErrors;
    }
}
