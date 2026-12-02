package de.stellenlotse.api.job;

/**
 * Filter für GET /jobs. Jeder Filter ist optional (null = nicht filtern).
 *
 * @param query          Suchbegriff in Titel oder Firmenname (Groß-/Kleinschreibung egal)
 * @param location       Teil des Orts, z. B. "Köln"
 * @param channelId      nur Stellen dieses Kanals
 * @param roleCategoryId nur Stellen dieser Rollenkategorie
 * @param notApplied     true = nur Stellen ohne jede Bewerbung (auch ohne geplante)
 */
public record JobSearchCriteria(
        String query, String location, Long channelId, Long roleCategoryId, boolean notApplied) {}
