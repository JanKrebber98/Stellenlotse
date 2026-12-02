package de.stellenlotse.api.webhook;

import java.net.http.HttpClient;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * HTTP-Client für den Mock-Service. Schickt einen Webhook weiter und übersetzt die
 * möglichen Fehler in {@link ForwardException} (wiederholbar oder nicht).
 */
@Component
public class MockServiceClient {

    private final RestClient restClient;

    public MockServiceClient(WebhookProperties properties) {
        WebhookProperties.Forward forward = properties.forward();
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(forward.connectTimeout()).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        // Ohne Timeouts könnte ein hängender Mock-Service den Hintergrund-Thread ewig blockieren
        requestFactory.setReadTimeout(forward.readTimeout());
        // RestClient.builder() statt eines Builder-Beans: Der Body ist schon fertiges JSON,
        // eine von Spring vorkonfigurierte JSON-Umwandlung wird nicht gebraucht.
        this.restClient = RestClient.builder()
                .baseUrl(forward.url().toString())
                .requestFactory(requestFactory)
                .build();
    }

    /**
     * Schickt den Inhalt per POST. Der Header Idempotency-Key (= eventId) erlaubt dem
     * Empfänger, eine Wiederholung zu erkennen, falls nur unsere Antwort verloren ging.
     */
    public void send(String eventId, String payloadJson) {
        try {
            restClient.post()
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("Idempotency-Key", eventId)
                    .body(payloadJson)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException ex) {
            HttpStatusCode status = ex.getStatusCode();
            boolean retryable = status.is5xxServerError() || status.value() == 429;
            throw new ForwardException("Mock-Service antwortete mit HTTP " + status.value(), retryable, ex);
        } catch (ResourceAccessException ex) {
            // Timeout, Verbindung abgelehnt, Netzwerkfehler
            throw new ForwardException("Mock-Service nicht erreichbar: " + rootMessage(ex), true, ex);
        }
    }

    private static String rootMessage(Throwable ex) {
        Throwable root = ex;
        while (root.getCause() != null) {
            root = root.getCause();
        }
        return root.getMessage() != null ? root.getMessage() : root.getClass().getSimpleName();
    }
}
