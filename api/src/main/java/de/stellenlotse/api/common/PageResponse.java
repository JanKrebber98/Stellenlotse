package de.stellenlotse.api.common;

import java.util.List;

/**
 * Eine Seite einer Ergebnisliste. `page` beginnt bei 0.
 *
 * @param items      Einträge dieser Seite
 * @param page       Seitennummer (0 = erste Seite)
 * @param size       gewünschte Seitengröße
 * @param totalItems Anzahl aller Treffer über alle Seiten
 * @param totalPages Anzahl der Seiten
 */
public record PageResponse<T>(List<T> items, int page, int size, long totalItems, int totalPages) {

    public static <T> PageResponse<T> of(List<T> items, int page, int size, long totalItems) {
        int totalPages = (int) Math.ceil((double) totalItems / size);
        return new PageResponse<>(items, page, size, totalItems, totalPages);
    }
}
