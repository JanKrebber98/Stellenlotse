package de.stellenlotse.api.common;

/**
 * Die Anfrage ist gültig, widerspricht aber dem aktuellen Zustand der Daten → HTTP 409.
 * Beispiele: Firma löschen, die noch Stellen hat; Firmenname doppelt.
 */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
