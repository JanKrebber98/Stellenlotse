package de.stellenlotse.api.webhook;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Unit-Test der Retry-Logik: Repository ist ein Mock, der HTTP-Client eine Fälschung mit
 * vorgegebenen Ergebnissen, und der Sleeper merkt sich die Wartezeiten statt zu warten.
 */
class WebhookForwarderTest {

    private static final long ID = 1L;
    private static final UUID EVENT_ID = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final List<Duration> BACKOFF = List.of(Duration.ofSeconds(1), Duration.ofSeconds(2), Duration.ofSeconds(4));

    /** Liefert pro Aufruf das nächste vorgegebene Ergebnis: null = Erfolg, sonst die Exception. */
    static class FakeClient extends MockServiceClient {
        final Deque<ForwardException> outcomes = new ArrayDeque<>();
        int calls;

        FakeClient() {
            super(properties());
        }

        @Override
        public void send(String eventId, String payloadJson) {
            calls++;
            ForwardException next = outcomes.poll();
            if (next != null) {
                throw next;
            }
        }
    }

    static class RecordingSleeper extends Sleeper {
        final List<Duration> waits = new ArrayList<>();

        @Override
        public void sleep(Duration duration) {
            waits.add(duration);
        }
    }

    private static WebhookProperties properties() {
        return new WebhookProperties("token", new WebhookProperties.Forward(
                URI.create("http://localhost:1/applications"), BACKOFF, Duration.ofSeconds(1), Duration.ofSeconds(1)));
    }

    private static ForwardException temporary() {
        return new ForwardException("Mock-Service antwortete mit HTTP 503", true, null);
    }

    private WebhookRepository repository;
    private FakeClient client;
    private RecordingSleeper sleeper;
    private WebhookForwarder forwarder;

    @BeforeEach
    void setUp() {
        repository = mock(WebhookRepository.class);
        when(repository.findById(ID)).thenReturn(Optional.of(new WebhookEvent(
                ID, EVENT_ID, 5L, ForwardStatus.PENDING, 0, null, OffsetDateTime.now(), null)));
        when(repository.findPayload(ID)).thenReturn("{}");
        client = new FakeClient();
        sleeper = new RecordingSleeper();
        forwarder = new WebhookForwarder(repository, client, sleeper, properties());
    }

    @Test
    void successOnFirstAttemptNeedsNoWaiting() {
        forwarder.forward(ID);

        verify(repository).markForwarded(ID, 1);
        assertThat(sleeper.waits).isEmpty();
        assertThat(client.calls).isEqualTo(1);
    }

    @Test
    void retriesWithGrowingBackoffUntilSuccess() {
        client.outcomes.add(temporary());
        client.outcomes.add(temporary());

        forwarder.forward(ID);

        verify(repository).recordFailedAttempt(ID, 1, "Mock-Service antwortete mit HTTP 503");
        verify(repository).recordFailedAttempt(ID, 2, "Mock-Service antwortete mit HTTP 503");
        verify(repository).markForwarded(ID, 3);
        assertThat(sleeper.waits).containsExactly(Duration.ofSeconds(1), Duration.ofSeconds(2));
    }

    @Test
    void givesUpAfterAllAttemptsAndMarksFailed() {
        for (int i = 0; i < 4; i++) {
            client.outcomes.add(temporary());
        }

        forwarder.forward(ID);

        assertThat(client.calls).isEqualTo(4);
        assertThat(sleeper.waits).containsExactly(Duration.ofSeconds(1), Duration.ofSeconds(2), Duration.ofSeconds(4));
        verify(repository).markFailed(ID, 4, "Mock-Service antwortete mit HTTP 503");
        verify(repository, never()).markForwarded(anyLong(), anyInt());
    }

    @Test
    void nonRetryableErrorStopsImmediately() {
        client.outcomes.add(new ForwardException("Mock-Service antwortete mit HTTP 400", false, null));

        forwarder.forward(ID);

        assertThat(client.calls).isEqualTo(1);
        assertThat(sleeper.waits).isEmpty();
        verify(repository).markFailed(ID, 1, "Mock-Service antwortete mit HTTP 400 (nicht wiederholbar)");
        verify(repository, never()).recordFailedAttempt(anyLong(), anyInt(), anyString());
    }
}
