package de.stellenlotse.api.webhook;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Datenbankzugriff für empfangene Webhooks und den Stand ihrer Weiterleitung. */
@Repository
public class WebhookRepository {

    private static final String COLUMNS = """
            id, event_id, application_id, forward_status::text AS forward_status, forward_attempts,
            last_error, received_at, forwarded_at""";

    private final JdbcClient jdbc;

    public WebhookRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Speichert den Webhook, falls die event_id neu ist.
     *
     * ON CONFLICT DO NOTHING + RETURNING liefert bei einer schon bekannten event_id keine
     * Zeile. Das funktioniert auch, wenn derselbe Webhook zweimal gleichzeitig ankommt:
     * Der zweite INSERT wartet auf den ersten und erkennt dann die Dublette.
     *
     * @return die neue id, oder leer, wenn es ein Duplikat ist
     */
    public Optional<Long> insertIfNew(UUID eventId, String payloadJson) {
        return jdbc.sql("""
                        INSERT INTO webhook_event (event_id, payload)
                        VALUES (:eventId, CAST(:payload AS jsonb))
                        ON CONFLICT (event_id) DO NOTHING
                        RETURNING id
                        """)
                .param("eventId", eventId)
                .param("payload", payloadJson)
                .query(Long.class)
                .optional();
    }

    public void linkApplication(long id, long applicationId) {
        jdbc.sql("UPDATE webhook_event SET application_id = :applicationId WHERE id = :id")
                .param("id", id)
                .param("applicationId", applicationId)
                .update();
    }

    public Optional<WebhookEvent> findById(long id) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM webhook_event WHERE id = :id")
                .param("id", id)
                .query(WebhookRepository::mapRow)
                .optional();
    }

    public Optional<WebhookEvent> findByEventId(UUID eventId) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM webhook_event WHERE event_id = :eventId")
                .param("eventId", eventId)
                .query(WebhookRepository::mapRow)
                .optional();
    }

    public List<WebhookEvent> findAll() {
        return jdbc.sql("SELECT " + COLUMNS + " FROM webhook_event ORDER BY received_at DESC, id DESC")
                .query(WebhookRepository::mapRow)
                .list();
    }

    /** Gespeicherter Inhalt als JSON-Text (für die Weiterleitung). */
    public String findPayload(long id) {
        return jdbc.sql("SELECT payload::text FROM webhook_event WHERE id = :id")
                .param("id", id)
                .query(String.class)
                .single();
    }

    /** Fehlgeschlagener Versuch, es wird aber noch einmal versucht. */
    public void recordFailedAttempt(long id, int attempts, String error) {
        jdbc.sql("UPDATE webhook_event SET forward_attempts = :attempts, last_error = :error WHERE id = :id")
                .param("id", id)
                .param("attempts", attempts)
                .param("error", error)
                .update();
    }

    public void markForwarded(long id, int attempts) {
        jdbc.sql("""
                        UPDATE webhook_event
                        SET forward_status = 'forwarded', forward_attempts = :attempts, forwarded_at = now()
                        WHERE id = :id
                        """)
                .param("id", id)
                .param("attempts", attempts)
                .update();
    }

    public void markFailed(long id, int attempts, String error) {
        jdbc.sql("""
                        UPDATE webhook_event
                        SET forward_status = 'failed', forward_attempts = :attempts, last_error = :error
                        WHERE id = :id
                        """)
                .param("id", id)
                .param("attempts", attempts)
                .param("error", error)
                .update();
    }

    private static WebhookEvent mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new WebhookEvent(
                rs.getLong("id"),
                rs.getObject("event_id", UUID.class),
                rs.getObject("application_id", Long.class),
                ForwardStatus.fromValue(rs.getString("forward_status")),
                rs.getInt("forward_attempts"),
                rs.getString("last_error"),
                rs.getObject("received_at", OffsetDateTime.class),
                rs.getObject("forwarded_at", OffsetDateTime.class));
    }
}
