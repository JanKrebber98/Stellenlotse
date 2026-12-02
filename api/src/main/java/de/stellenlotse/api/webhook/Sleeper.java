package de.stellenlotse.api.webhook;

import java.time.Duration;
import org.springframework.stereotype.Component;

/**
 * Wartet zwischen zwei Versuchen. Eigene Klasse, damit Unit-Tests die Wartezeiten
 * prüfen können, ohne wirklich 7 Sekunden zu warten.
 */
@Component
public class Sleeper {

    public void sleep(Duration duration) throws InterruptedException {
        Thread.sleep(duration);
    }
}
