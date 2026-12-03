package com.lunixi.sdk.payment;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.lunixi.sdk.exception.ConfigurationException;
import com.lunixi.sdk.webhook.WebhookEvent;

/**
 * The connection of a verified {@code payment.connection.status_changed} webhook ({@link PaymentConnectionEvents}):
 * the fields of {@link #FIELDS}; read other fields with {@link #raw()}.
 */
public final class PaymentConnectionStatusChanged {
    /** Fields of the event {@code data}. */
    public static final List<String> FIELDS = List.of("credentialId", "merchantId", "providerCode", "displayName",
            "environment", "status", "previousStatus");

    private final Map<String, Object> data;

    private PaymentConnectionStatusChanged(Map<String, Object> data) { this.data = Collections.unmodifiableMap(new LinkedHashMap<>(data)); }

    /**
     * Reads a verified event.
     *
     * @param event the verified webhook event
     * @return the connection change
     * @throws ConfigurationException when the event is not {@code payment.connection.status_changed}
     */
    public static PaymentConnectionStatusChanged fromEvent(WebhookEvent event) {
        if (event == null || !PaymentConnectionEvents.STATUS_CHANGED.equals(event.type())) {
            throw new ConfigurationException("Expected a '" + PaymentConnectionEvents.STATUS_CHANGED + "' event, got '"
                    + (event == null ? null : event.type()) + "'.");
        }
        return new PaymentConnectionStatusChanged(event.data() == null ? Map.of() : event.data());
    }

    /** @return the connection id */
    public String credentialId() { return text("credentialId"); }

    /** @return your merchant id */
    public String merchantId() { return text("merchantId"); }

    /** @return the provider code */
    public String providerCode() { return text("providerCode"); }

    /** @return the name of the connection */
    public String displayName() { return text("displayName"); }

    /** @return the connection's environment (a {@link PaymentConnectionEnvironment} value) */
    public String environment() { return text("environment"); }

    /** @return the new status (a {@link PaymentConnectionStatus} value; {@code DELETED} when the connection was deleted) */
    public String status() { return text("status"); }

    /** @return the status before the change */
    public String previousStatus() { return text("previousStatus"); }

    /** @return whether the connection was deleted */
    public boolean deleted() { return PaymentConnectionStatus.DELETED.equals(status()); }

    /** @return the whole event data */
    public Map<String, Object> raw() { return data; }

    private String text(String key) {
        Object value = data.get(key);
        return value == null ? "" : String.valueOf(value);
    }
}
