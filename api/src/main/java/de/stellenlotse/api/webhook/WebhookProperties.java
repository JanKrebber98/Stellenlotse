package de.stellenlotse.api.webhook;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Einstellungen unter "webhook.*" in application.properties.
 *
 * @param token   gemeinsames Geheimnis, das der Absender im Header X-Webhook-Token schickt
 * @param forward Einstellungen für die Weiterleitung an den Mock-Service
 */
@ConfigurationProperties("webhook")
public record WebhookProperties(String token, Forward forward) {

    /**
     * @param url            Ziel der Weiterleitung
     * @param backoff        Wartezeiten zwischen den Versuchen, z. B. 1s,2s,4s
     *                       (= 1 Versuch + 3 Wiederholungen)
     * @param connectTimeout maximale Zeit für den Verbindungsaufbau
     * @param readTimeout    maximale Zeit für die Antwort
     */
    public record Forward(URI url, List<Duration> backoff, Duration connectTimeout, Duration readTimeout) {

        public int maxAttempts() {
            return backoff.size() + 1;
        }
    }
}
