package de.stellenlotse.api.webhook;

/**
 * Weiterleitung fehlgeschlagen. `retryable` entscheidet, ob ein neuer Versuch Sinn ergibt:
 * <ul>
 *   <li>ja: Server-Fehler (5xx), 429 Too Many Requests, Timeout, keine Verbindung</li>
 *   <li>nein: andere Client-Fehler (4xx), z. B. 400. Dieselbe Anfrage würde wieder scheitern.</li>
 * </ul>
 */
public class ForwardException extends RuntimeException {

    private final boolean retryable;

    public ForwardException(String message, boolean retryable, Throwable cause) {
        super(message, cause);
        this.retryable = retryable;
    }

    public boolean isRetryable() {
        return retryable;
    }
}
