package de.stellenlotse.api.webhook;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.stellenlotse.api.common.UnauthorizedException;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Unit-Test der Token-Prüfung. Nur checkToken wird benutzt, deshalb sind die übrigen Abhängigkeiten null. */
class WebhookTokenTest {

    private static WebhookService serviceWithToken(String token) {
        WebhookProperties properties = new WebhookProperties(token, new WebhookProperties.Forward(
                URI.create("http://localhost:1"), List.of(), Duration.ofSeconds(1), Duration.ofSeconds(1)));
        return new WebhookService(null, null, null, null, null, null, null, properties, null);
    }

    @Test
    void correctTokenIsAccepted() {
        assertThatNoException().isThrownBy(() -> serviceWithToken("geheim").checkToken("geheim"));
    }

    @Test
    void wrongOrMissingTokenIsRejected() {
        WebhookService service = serviceWithToken("geheim");

        assertThatThrownBy(() -> service.checkToken("falsch")).isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> service.checkToken("geheim ")).isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> service.checkToken(null)).isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void withoutConfiguredTokenEverythingIsRejected() {
        // Sicherer Standard: Fehlt WEBHOOK_TOKEN, ist der Endpunkt zu, statt offen
        assertThatThrownBy(() -> serviceWithToken("").checkToken("")).isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> serviceWithToken(null).checkToken("irgendwas"))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Webhook-Empfang ist nicht eingerichtet.");
    }
}
