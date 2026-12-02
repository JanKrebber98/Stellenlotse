package de.stellenlotse.api.common;

/** Fehlende oder falsche Zugangsdaten (z. B. Webhook-Token) → HTTP 401. */
public class UnauthorizedException extends RuntimeException {

    public UnauthorizedException(String message) {
        super(message);
    }
}
