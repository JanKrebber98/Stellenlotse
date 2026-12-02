package de.stellenlotse.api.webhook;

import java.net.URI;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Empfang von Webhooks und Einsicht in ihren Verarbeitungsstand. */
@RestController
@RequestMapping("/webhooks")
public class WebhookController {

    private final WebhookService service;

    public WebhookController(WebhookService service) {
        this.service = service;
    }

    /**
     * Neue Bewerbung per Webhook.
     *
     * <ul>
     *   <li>202 Accepted: gespeichert, Weiterleitung läuft im Hintergrund.
     *       Location zeigt auf /webhooks/events/{id}, dort sieht man den Stand.</li>
     *   <li>200 OK: Diese eventId kam schon einmal; nichts wurde neu angelegt.</li>
     *   <li>401: Token fehlt oder ist falsch. 400: ungültige Daten.</li>
     * </ul>
     *
     * Der Token wird geprüft, bevor der Body validiert wird: Fremde erfahren so nichts
     * über das erwartete Format.
     */
    @PostMapping(path = "/applications", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<WebhookEvent> receiveApplication(
            @RequestHeader(name = "X-Webhook-Token", required = false) String token,
            @RequestBody String rawBody) {
        service.checkToken(token);
        WebhookService.Received received = service.receive(service.parseAndValidate(rawBody));

        if (received.duplicate()) {
            return ResponseEntity.ok(received.event());
        }
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/webhooks/events/{id}").buildAndExpand(received.event().id()).toUri();
        return ResponseEntity.accepted().location(location).body(received.event());
    }

    @GetMapping("/events")
    public List<WebhookEvent> listEvents() {
        return service.findAll();
    }

    @GetMapping("/events/{id}")
    public WebhookEvent getEvent(@PathVariable long id) {
        return service.get(id);
    }
}
