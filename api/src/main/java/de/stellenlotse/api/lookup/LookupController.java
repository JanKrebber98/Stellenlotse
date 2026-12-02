package de.stellenlotse.api.lookup;

import de.stellenlotse.api.application.ApplicationStatus;
import java.util.Arrays;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Werte für Dropdowns im Frontend. Nur lesend, deshalb ohne eigenen Service:
 * Die Abfragen sind so einfach, dass eine weitere Schicht nichts bringen würde.
 */
@RestController
public class LookupController {

    private final JdbcClient jdbc;

    public LookupController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/channels")
    public List<LookupItem> channels() {
        return jdbc.sql("SELECT id, name FROM channel ORDER BY name")
                .query((rs, row) -> new LookupItem(rs.getLong("id"), rs.getString("name")))
                .list();
    }

    @GetMapping("/role-categories")
    public List<LookupItem> roleCategories() {
        return jdbc.sql("SELECT id, name FROM role_category ORDER BY name")
                .query((rs, row) -> new LookupItem(rs.getLong("id"), rs.getString("name")))
                .list();
    }

    /** Alle Status in der Reihenfolge des Bewerbungsablaufs (wie das ENUM in der DB). */
    @GetMapping("/application-statuses")
    public List<String> applicationStatuses() {
        return Arrays.stream(ApplicationStatus.values()).map(ApplicationStatus::value).toList();
    }
}
