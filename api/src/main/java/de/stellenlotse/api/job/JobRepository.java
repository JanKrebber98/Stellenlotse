package de.stellenlotse.api.job;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Suche in den gefundenen Stellen mit Filtern und Paging.
 *
 * Die WHERE-Bedingungen werden je nach gesetzten Filtern zusammengesetzt. Dabei kommen
 * nur feste SQL-Bausteine in den String; alle Werte des Aufrufers gehen als Parameter
 * an die Datenbank. So ist auch die dynamische Abfrage sicher gegen SQL-Injection.
 */
@Repository
public class JobRepository {

    private static final String FROM = """
            FROM job j
            JOIN company c             ON c.id = j.company_id
            LEFT JOIN channel ch       ON ch.id = j.channel_id
            LEFT JOIN role_category rc ON rc.id = j.role_category_id
            """;

    private static final String SELECT = """
            SELECT j.id, j.title, c.id AS company_id, c.name AS company_name, j.location,
                   ch.name AS channel, rc.name AS role_category, j.url, j.reference_number,
                   (SELECT count(*) FROM application a WHERE a.job_id = j.id) AS application_count,
                   j.created_at
            """;

    private final JdbcClient jdbc;

    public JobRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Eine Seite der Treffer, neueste Stellen zuerst. */
    public List<Job> search(JobSearchCriteria criteria, int page, int size) {
        Where where = buildWhere(criteria);
        return jdbc.sql(SELECT + FROM + where.sql() + " ORDER BY j.created_at DESC, j.id DESC LIMIT :limit OFFSET :offset")
                .params(where.params())
                .param("limit", size)
                .param("offset", (long) page * size)
                .query(JobRepository::mapRow)
                .list();
    }

    /** Anzahl aller Treffer (für totalItems und totalPages). */
    public long count(JobSearchCriteria criteria) {
        Where where = buildWhere(criteria);
        return jdbc.sql("SELECT count(*) " + FROM + where.sql())
                .params(where.params())
                .query(Long.class)
                .single();
    }

    public Optional<Job> findById(long id) {
        return jdbc.sql(SELECT + FROM + " WHERE j.id = :id")
                .param("id", id)
                .query(JobRepository::mapRow)
                .optional();
    }

    /**
     * id der Stelle mit diesem Titel bei dieser Firma (Groß-/Kleinschreibung egal);
     * legt sie an, falls es sie noch nicht gibt. Für Webhooks, die eine Bewerbung melden.
     *
     * Titel sind in job nicht UNIQUE, deshalb erst suchen, dann anlegen. Das läuft in der
     * Transaktion des Aufrufers.
     */
    public long findOrCreate(long companyId, String title, String location, Long channelId) {
        Optional<Long> existing = jdbc.sql("""
                        SELECT id FROM job
                        WHERE company_id = :companyId AND lower(title) = lower(:title)
                        ORDER BY id
                        LIMIT 1
                        """)
                .param("companyId", companyId)
                .param("title", title.trim())
                .query(Long.class)
                .optional();
        if (existing.isPresent()) {
            return existing.get();
        }
        Map<String, Object> params = new HashMap<>();
        params.put("companyId", companyId);
        params.put("title", title.trim());
        params.put("location", location == null || location.isBlank() ? null : location.trim());
        params.put("channelId", channelId);
        return jdbc.sql("""
                        INSERT INTO job (company_id, channel_id, title, location)
                        VALUES (:companyId, :channelId, :title, :location)
                        RETURNING id
                        """)
                .params(params)
                .query(Long.class)
                .single();
    }

    /**
     * Wie {@link #findOrCreate}, aber für von Hand eingegebene Stellen: mit Link und mit Vergleich des Orts.
     * Gleicher Titel an einem anderen Ort ist eine eigene Stelle. Bei einer vorhandenen Stelle werden
     * nur leere Felder ergänzt, gespeicherte Angaben bleiben.
     */
    public long findOrCreateManual(long companyId, String title, String location, Long channelId, String url) {
        Map<String, Object> params = new HashMap<>();
        params.put("companyId", companyId);
        params.put("title", title.trim());
        params.put("location", hasText(location) ? location.trim() : null);
        params.put("channelId", channelId);
        params.put("url", hasText(url) ? url.trim() : null);

        // CAST, weil PostgreSQL bei "NULL IS NULL" den Typ des Parameters nicht erkennen kann
        return jdbc.sql("""
                        UPDATE job
                        SET location = coalesce(location, CAST(:location AS text)),
                            channel_id = coalesce(channel_id, CAST(:channelId AS bigint)),
                            url = coalesce(url, CAST(:url AS text)),
                            updated_at = now()
                        WHERE id = (
                            SELECT id FROM job
                            WHERE company_id = :companyId AND lower(title) = lower(:title)
                              AND (CAST(:location AS text) IS NULL OR location IS NULL
                                   OR lower(location) = lower(CAST(:location AS text)))
                            ORDER BY location IS NULL, id
                            LIMIT 1)
                        RETURNING id
                        """)
                .params(params)
                .query(Long.class)
                .optional()
                .orElseGet(() -> jdbc.sql("""
                                INSERT INTO job (company_id, channel_id, title, location, url)
                                VALUES (:companyId, :channelId, :title, :location, :url)
                                RETURNING id
                                """)
                        .params(params)
                        .query(Long.class)
                        .single());
    }

    public boolean channelExists(long channelId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM channel WHERE id = :id)")
                .param("id", channelId)
                .query(Boolean.class)
                .single();
    }

    /** WHERE-Teil und die zugehörigen Parameter. */
    record Where(String sql, Map<String, Object> params) {}

    static Where buildWhere(JobSearchCriteria criteria) {
        List<String> conditions = new ArrayList<>();
        Map<String, Object> params = new HashMap<>();

        if (hasText(criteria.query())) {
            conditions.add("(j.title ILIKE :query ESCAPE '\\' OR c.name ILIKE :query ESCAPE '\\')");
            params.put("query", containsPattern(criteria.query()));
        }
        if (hasText(criteria.location())) {
            conditions.add("j.location ILIKE :location ESCAPE '\\'");
            params.put("location", containsPattern(criteria.location()));
        }
        if (criteria.channelId() != null) {
            conditions.add("j.channel_id = :channelId");
            params.put("channelId", criteria.channelId());
        }
        if (criteria.roleCategoryId() != null) {
            conditions.add("j.role_category_id = :roleCategoryId");
            params.put("roleCategoryId", criteria.roleCategoryId());
        }
        if (criteria.notApplied()) {
            conditions.add("NOT EXISTS (SELECT 1 FROM application a WHERE a.job_id = j.id)");
        }

        String sql = conditions.isEmpty() ? "" : " WHERE " + String.join(" AND ", conditions);
        return new Where(sql, params);
    }

    /**
     * Macht aus einer Eingabe ein LIKE-Muster "enthält". % und _ aus der Eingabe werden
     * maskiert, sonst würde die Suche nach "100%" alles finden, was mit "100" beginnt.
     */
    static String containsPattern(String input) {
        String escaped = input.trim()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static Job mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new Job(
                rs.getLong("id"),
                rs.getString("title"),
                rs.getLong("company_id"),
                rs.getString("company_name"),
                rs.getString("location"),
                rs.getString("channel"),
                rs.getString("role_category"),
                rs.getString("url"),
                rs.getString("reference_number"),
                rs.getInt("application_count"),
                rs.getObject("created_at", OffsetDateTime.class));
    }
}
