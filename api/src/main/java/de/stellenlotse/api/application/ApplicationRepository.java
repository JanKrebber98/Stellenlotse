package de.stellenlotse.api.application;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Datenbankzugriff für Bewerbungen. */
@Repository
public class ApplicationRepository {

    /** Bewerbung mit Stelle, Firma und Kontakt in einer Abfrage. */
    private static final String SELECT = """
            SELECT a.id, a.job_id, j.title AS job_title, c.id AS company_id, c.name AS company_name,
                   a.contact_id, ct.name AS contact_name, a.applied_at, a.status::text AS status,
                   a.response_at, a.notes, a.created_at, a.updated_at
            FROM application a
            JOIN job j          ON j.id = a.job_id
            JOIN company c      ON c.id = j.company_id
            LEFT JOIN contact ct ON ct.id = a.contact_id
            """;

    private final JdbcClient jdbc;

    public ApplicationRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Alle Bewerbungen, neueste zuerst (geplante ohne Datum ganz oben). Optional nach Status gefiltert. */
    public List<Application> findAll(ApplicationStatus status) {
        // Der Filter ist immer im SQL; ist status NULL, greift er nicht. So bleibt die Abfrage fest.
        return jdbc.sql(SELECT + """
                        WHERE (CAST(:status AS application_status) IS NULL
                               OR a.status = CAST(:status AS application_status))
                        ORDER BY a.applied_at DESC NULLS FIRST, a.id DESC
                        """)
                .param("status", status == null ? null : status.value())
                .query(ApplicationRepository::mapRow)
                .list();
    }

    public Optional<Application> findById(long id) {
        return jdbc.sql(SELECT + " WHERE a.id = :id")
                .param("id", id)
                .query(ApplicationRepository::mapRow)
                .optional();
    }

    /** Legt die Bewerbung an und gibt die neue id zurück. */
    public long insert(ApplicationRequest request) {
        return jdbc.sql("""
                        INSERT INTO application (job_id, contact_id, applied_at, status, response_at, notes)
                        VALUES (:jobId, :contactId, :appliedAt, CAST(:status AS application_status),
                                :responseAt, :notes)
                        RETURNING id
                        """)
                .params(toParams(request))
                .query(Long.class)
                .single();
    }

    /** Ersetzt alle Felder. false, wenn es die id nicht gibt. */
    public boolean update(long id, ApplicationRequest request) {
        return jdbc.sql("""
                        UPDATE application
                        SET job_id = :jobId, contact_id = :contactId, applied_at = :appliedAt,
                            status = CAST(:status AS application_status), response_at = :responseAt,
                            notes = :notes, updated_at = now()
                        WHERE id = :id
                        """)
                .params(toParams(request))
                .param("id", id)
                .update() == 1;
    }

    public boolean deleteById(long id) {
        return jdbc.sql("DELETE FROM application WHERE id = :id").param("id", id).update() == 1;
    }

    /** Firma der Stelle, oder leer, wenn es die Stelle nicht gibt. */
    public Optional<Long> findCompanyIdOfJob(long jobId) {
        return jdbc.sql("SELECT company_id FROM job WHERE id = :id").param("id", jobId).query(Long.class).optional();
    }

    /** Firma des Kontakts, oder leer, wenn es den Kontakt nicht gibt. */
    public Optional<Long> findCompanyIdOfContact(long contactId) {
        return jdbc.sql("SELECT company_id FROM contact WHERE id = :id").param("id", contactId).query(Long.class).optional();
    }

    private static Map<String, Object> toParams(ApplicationRequest request) {
        // HashMap statt Map.of: Map.of erlaubt keine null-Werte (contactId, Daten, notes sind optional)
        Map<String, Object> params = new HashMap<>();
        params.put("jobId", request.jobId());
        params.put("contactId", request.contactId());
        params.put("appliedAt", request.appliedAt());
        params.put("status", request.status().value());
        params.put("responseAt", request.responseAt());
        params.put("notes", request.notes() == null || request.notes().isBlank() ? null : request.notes());
        return params;
    }

    private static Application mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new Application(
                rs.getLong("id"),
                rs.getLong("job_id"),
                rs.getString("job_title"),
                rs.getLong("company_id"),
                rs.getString("company_name"),
                rs.getObject("contact_id", Long.class),
                rs.getString("contact_name"),
                rs.getObject("applied_at", LocalDate.class),
                ApplicationStatus.fromValue(rs.getString("status")),
                rs.getObject("response_at", LocalDate.class),
                rs.getString("notes"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class));
    }
}
