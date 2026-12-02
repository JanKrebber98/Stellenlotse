package de.stellenlotse.api.webhook;

import de.stellenlotse.api.application.ApplicationRepository;
import de.stellenlotse.api.application.ApplicationRequest;
import de.stellenlotse.api.application.ApplicationStatus;
import de.stellenlotse.api.common.InvalidReferenceException;
import de.stellenlotse.api.common.NotFoundException;
import de.stellenlotse.api.common.RequestValidationException;
import de.stellenlotse.api.common.UnauthorizedException;
import de.stellenlotse.api.company.CompanyRepository;
import de.stellenlotse.api.error.ApiError;
import de.stellenlotse.api.job.JobRepository;
import jakarta.validation.Validator;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Empfang von Webhooks: Token prüfen, speichern, Bewerbung anlegen.
 * Die Weiterleitung passiert danach im Hintergrund ({@link WebhookForwarder}).
 */
@Service
public class WebhookService {

    private static final Logger log = LoggerFactory.getLogger(WebhookService.class);

    private final WebhookRepository webhooks;
    private final CompanyRepository companies;
    private final JobRepository jobs;
    private final ApplicationRepository applications;
    private final JdbcClient jdbc;
    private final JsonMapper jsonMapper;
    private final ApplicationEventPublisher events;
    private final WebhookProperties properties;
    private final Validator validator;

    public WebhookService(
            WebhookRepository webhooks,
            CompanyRepository companies,
            JobRepository jobs,
            ApplicationRepository applications,
            JdbcClient jdbc,
            JsonMapper jsonMapper,
            ApplicationEventPublisher events,
            WebhookProperties properties,
            Validator validator) {
        this.validator = validator;
        this.webhooks = webhooks;
        this.companies = companies;
        this.jobs = jobs;
        this.applications = applications;
        this.jdbc = jdbc;
        this.jsonMapper = jsonMapper;
        this.events = events;
        this.properties = properties;
    }

    /** Ergebnis des Empfangs: das gespeicherte Event und ob es eine Dublette war. */
    public record Received(WebhookEvent event, boolean duplicate) {}

    /**
     * Prüft den Token. MessageDigest.isEqual vergleicht in konstanter Zeit: Ein normales
     * equals() bricht beim ersten falschen Zeichen ab, und an der Antwortzeit könnte ein
     * Angreifer den Token Zeichen für Zeichen erraten (Timing-Angriff).
     */
    public void checkToken(String providedToken) {
        String expected = properties.token();
        if (expected == null || expected.isBlank()) {
            log.warn("webhook.token ist nicht gesetzt (WEBHOOK_TOKEN in der .env) - alle Webhooks werden abgelehnt");
            throw new UnauthorizedException("Webhook-Empfang ist nicht eingerichtet.");
        }
        if (providedToken == null
                || !MessageDigest.isEqual(
                        expected.getBytes(StandardCharsets.UTF_8), providedToken.getBytes(StandardCharsets.UTF_8))) {
            throw new UnauthorizedException("Header X-Webhook-Token fehlt oder ist falsch.");
        }
    }

    /**
     * Liest den Body und prüft ihn wie @Valid es täte. Hier von Hand, weil der Controller
     * zuerst den Token prüfen soll und den Body deshalb als Text entgegennimmt.
     */
    public WebhookApplicationRequest parseAndValidate(String rawBody) {
        WebhookApplicationRequest request;
        try {
            request = jsonMapper.readValue(rawBody, WebhookApplicationRequest.class);
        } catch (JacksonException ex) {
            throw new RequestValidationException(
                    "Der Request-Body ist kein gültiges JSON oder enthält ungültige Werte.", List.of());
        }
        if (request == null) {
            throw new RequestValidationException("Der Request-Body ist leer.", List.of());
        }
        List<ApiError.FieldError> errors = validator.validate(request).stream()
                .map(v -> new ApiError.FieldError(v.getPropertyPath().toString(), v.getMessage()))
                .sorted(Comparator.comparing(ApiError.FieldError::field))
                .toList();
        if (!errors.isEmpty()) {
            throw new RequestValidationException("Die Anfrage ist ungültig.", errors);
        }
        return request;
    }

    /**
     * Speichert den Webhook und legt Firma, Stelle und Bewerbung an, alles in einer Transaktion.
     *
     * Reihenfolge ist wichtig: Zuerst wird das Event gespeichert. Ist die eventId schon
     * bekannt, passiert sonst nichts (Idempotenz) und es wird das vorhandene Event zurückgegeben.
     */
    @Transactional
    public Received receive(WebhookApplicationRequest request) {
        Optional<Long> newId = webhooks.insertIfNew(request.eventId(), jsonMapper.writeValueAsString(request));
        if (newId.isEmpty()) {
            log.info("Webhook {} wurde schon empfangen, wird nicht noch einmal verarbeitet", request.eventId());
            WebhookEvent existing = webhooks.findByEventId(request.eventId()).orElseThrow();
            return new Received(existing, true);
        }
        long id = newId.get();

        Long channelId = findChannelId(request.channel());
        long companyId = companies.findOrCreateByName(request.companyName());
        long jobId = jobs.findOrCreate(companyId, request.jobTitle(), request.location(), channelId);
        long applicationId = applications.insert(new ApplicationRequest(
                jobId, null, request.appliedAt(), ApplicationStatus.APPLIED, null, request.notes()));
        webhooks.linkApplication(id, applicationId);

        // Weiterleitung erst nach dem Commit, siehe WebhookForwarder
        events.publishEvent(new WebhookReceivedEvent(id));
        return new Received(webhooks.findById(id).orElseThrow(), false);
    }

    public WebhookEvent get(long id) {
        return webhooks.findById(id).orElseThrow(() -> NotFoundException.of("Webhook-Event", id));
    }

    public List<WebhookEvent> findAll() {
        return webhooks.findAll();
    }

    private Long findChannelId(String channel) {
        if (channel == null || channel.isBlank()) {
            return null;
        }
        return jdbc.sql("SELECT id FROM channel WHERE lower(name) = lower(:name)")
                .param("name", channel.trim())
                .query(Long.class)
                .optional()
                .orElseThrow(() -> new InvalidReferenceException("channel", "Kanal '" + channel + "' existiert nicht"));
    }
}
