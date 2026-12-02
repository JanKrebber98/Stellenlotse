package de.stellenlotse.api.webhook;

/**
 * Spring-internes Ereignis: Ein neuer Webhook wurde gespeichert.
 * Der {@link WebhookForwarder} reagiert darauf erst NACH dem Commit (siehe dort).
 */
public record WebhookReceivedEvent(long webhookEventId) {}
