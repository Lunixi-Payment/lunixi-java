package com.lunixi.sdk.subscription;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import com.lunixi.sdk.exception.ConfigurationException;
import com.lunixi.sdk.webhook.WebhookEvent;

/**
 * The {@code data} of a verified {@code subscription.routing_pin_blocked} webhook
 * ({@link SubscriptionRoutes#ROUTING_PIN_BLOCKED_FIELDS}): a charge of the subscription stopped because of its
 * routing pin.
 */
public final class SubscriptionRoutingPinBlocked {
    private final Map<String, Object> data;

    private SubscriptionRoutingPinBlocked(Map<String, Object> data) {
        this.data = Collections.unmodifiableMap(new LinkedHashMap<>(data));
    }

    /**
     * Reads a verified event.
     *
     * @param event the verified webhook event
     * @return the block
     * @throws ConfigurationException when the event is not {@code subscription.routing_pin_blocked}
     */
    public static SubscriptionRoutingPinBlocked fromEvent(WebhookEvent event) {
        if (event == null || !SubscriptionEvents.ROUTING_PIN_BLOCKED.equals(event.type())) {
            throw new ConfigurationException("Expected a '" + SubscriptionEvents.ROUTING_PIN_BLOCKED + "' event, got '"
                    + (event == null ? null : event.type()) + "'.");
        }
        return new SubscriptionRoutingPinBlocked(event.data() == null ? Map.of() : event.data());
    }

    /** @return the subscription id */
    public String subscriptionId() { return text("subscriptionId"); }

    /** @return the invoice id */
    public String invoiceId() { return text("invoiceId"); }

    /** @return the pin (given fields only) */
    public Map<String, String> routing() { return SubscriptionRouting.pinOf(data.get("routing")); }

    /** @return the {@code payment.routing.*} error code */
    public String code() { return text("code"); }

    /** @return a {@link com.lunixi.sdk.payment.RoutingPinReason} value, or {@code null} */
    public String reason() { return optional("reason"); }

    /** @return the ISO 8601 time of the block, or {@code null} */
    public String blockedAt() { return optional("blockedAt"); }

    /** @return the whole event data */
    public Map<String, Object> raw() { return data; }

    private String text(String key) {
        Object value = data.get(key);
        return value == null ? "" : String.valueOf(value);
    }

    private String optional(String key) {
        return data.get(key) instanceof String value && !value.isEmpty() ? value : null;
    }
}
