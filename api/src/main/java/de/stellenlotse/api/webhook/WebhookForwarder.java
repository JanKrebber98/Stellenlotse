package de.stellenlotse.api.webhook;

import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Leitet gespeicherte Webhooks an den Mock-Service weiter, mit Retry und Backoff.
 *
 * <ul>
 *   <li><b>AFTER_COMMIT:</b> Erst wenn der Webhook sicher in der Datenbank steht, wird
 *       weitergeleitet. Würde die Transaktion zurückgerollt, ginge nichts nach außen.</li>
 *   <li><b>@Async:</b> Läuft in einem eigenen Thread. Der Absender bekommt sofort 202 und
 *       wartet nicht auf bis zu 7 Sekunden Retries.</li>
 *   <li><b>Backoff:</b> 1 s, 2 s, 4 s zwischen den Versuchen. Die Pausen werden länger,
 *       damit ein überlasteter Dienst Zeit zum Erholen hat.</li>
 * </ul>
 */
@Component
public class WebhookForwarder {

    private static final Logger log = LoggerFactory.getLogger(WebhookForwarder.class);

    private final WebhookRepository webhooks;
    private final MockServiceClient client;
    private final Sleeper sleeper;
    private final List<Duration> backoff;

    public WebhookForwarder(
            WebhookRepository webhooks, MockServiceClient client, Sleeper sleeper, WebhookProperties properties) {
        this.webhooks = webhooks;
        this.client = client;
        this.sleeper = sleeper;
        this.backoff = properties.forward().backoff();
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onWebhookReceived(WebhookReceivedEvent event) {
        forward(event.webhookEventId());
    }

    /**
     * Ein Versuch plus so viele Wiederholungen, wie Wartezeiten konfiguriert sind.
     * Jeder Versuch wird in der Datenbank festgehalten, damit man den Verlauf sieht.
     */
    public void forward(long id) {
        WebhookEvent event = webhooks.findById(id).orElseThrow();
        String payload = webhooks.findPayload(id);
        int maxAttempts = backoff.size() + 1;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                client.send(event.eventId().toString(), payload);
                webhooks.markForwarded(id, attempt);
                log.info("Webhook {} weitergeleitet (Versuch {})", event.eventId(), attempt);
                return;
            } catch (ForwardException ex) {
                if (!ex.isRetryable()) {
                    webhooks.markFailed(id, attempt, ex.getMessage() + " (nicht wiederholbar)");
                    log.warn("Webhook {} endgültig fehlgeschlagen: {}", event.eventId(), ex.getMessage());
                    return;
                }
                if (attempt == maxAttempts) {
                    webhooks.markFailed(id, attempt, ex.getMessage());
                    log.warn("Webhook {} nach {} Versuchen fehlgeschlagen: {}", event.eventId(), attempt, ex.getMessage());
                    return;
                }
                webhooks.recordFailedAttempt(id, attempt, ex.getMessage());
                Duration wait = backoff.get(attempt - 1);
                log.info("Webhook {}: Versuch {} fehlgeschlagen ({}), neuer Versuch in {} ms",
                        event.eventId(), attempt, ex.getMessage(), wait.toMillis());
                try {
                    sleeper.sleep(wait);
                } catch (InterruptedException interrupted) {
                    // Anwendung wird beendet: Status bleibt "pending", Interrupt-Flag wiederherstellen
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }
}
