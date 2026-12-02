package de.stellenlotse.api.webhook;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Ein empfangener Webhook mit dem Stand der Weiterleitung (Tabelle webhook_event). */
public record WebhookEvent(
        long id,
        UUID eventId,
        Long applicationId,
        ForwardStatus forwardStatus,
        int forwardAttempts,
        String lastError,
        OffsetDateTime receivedAt,
        OffsetDateTime forwardedAt) {}
