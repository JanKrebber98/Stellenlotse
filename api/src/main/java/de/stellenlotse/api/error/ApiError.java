package de.stellenlotse.api.error;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Einheitliches Fehlerformat für alle Fehlerantworten der API.
 *
 * <pre>
 * {
 *   "timestamp": "2026-12-02T10:15:30+01:00",
 *   "status": 400,
 *   "error": "Bad Request",
 *   "message": "Die Anfrage ist ungültig.",
 *   "path": "/applications",
 *   "fieldErrors": [ { "field": "appliedAt", "message": "..." } ]
 * }
 * </pre>
 */
public record ApiError(
        OffsetDateTime timestamp,
        int status,
        String error,
        String message,
        String path,
        List<FieldError> fieldErrors) {

    /** Fehler zu einem einzelnen Feld des Requests. */
    public record FieldError(String field, String message) {}
}
