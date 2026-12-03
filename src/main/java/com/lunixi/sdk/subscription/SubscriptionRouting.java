package com.lunixi.sdk.subscription;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import com.lunixi.sdk.payment.RoutingPin;

/**
 * {@code routing} of a subscription with a pin ({@link SubscriptionRoutes#ROUTING_FIELDS}): the pin of its charges
 * ({@link #requested()}, given fields only) and, while the charges are stopped by the pin, the block
 * ({@link #blockCode()} {@code payment.routing.*}, {@link #blockReason()}, {@link #blockedAt()}).
 */
public final class SubscriptionRouting {
    private final Map<String, Object> data;

    private SubscriptionRouting(Map<String, Object> data) { this.data = Collections.unmodifiableMap(data); }

    /**
     * Reads {@code routing} of a subscription (the {@code data} of a subscription call, or one list row).
     *
     * @param subscription the subscription
     * @return the routing, or {@code null} when the subscription has no pin
     */
    @SuppressWarnings("unchecked")
    public static SubscriptionRouting of(Map<String, ?> subscription) {
        if (subscription == null) { return null; }
        Object data = subscription.containsKey("data") ? subscription.get("data") : subscription;
        if (!(data instanceof Map<?, ?> map) || !(map.get("routing") instanceof Map<?, ?> routing)) { return null; }
        return new SubscriptionRouting(new LinkedHashMap<>((Map<String, Object>) routing));
    }

    /**
     * The given fields of a pin map ({@code providerCode}, {@code credentialId}, {@code mode}).
     *
     * @param value the pin map
     * @return its given fields
     */
    static Map<String, String> pinOf(Object value) {
        Map<String, String> pin = new LinkedHashMap<>();
        if (value instanceof Map<?, ?> map) {
            for (String field : RoutingPin.FIELDS) {
                if (map.get(field) instanceof String text && !text.isEmpty()) {
                    pin.put(field, text);
                }
            }
        }
        return Collections.unmodifiableMap(pin);
    }

    /** @return the pin of the charges (given fields only) */
    public Map<String, String> requested() { return pinOf(data.get("requested")); }

    /** @return whether the charges are stopped by the pin */
    public boolean blocked() { return data.get("blocked") instanceof Map<?, ?>; }

    /** @return the {@code payment.routing.*} code of the block, or {@code null} */
    public String blockCode() { return blockField("code"); }

    /** @return a {@link com.lunixi.sdk.payment.RoutingPinReason} value, or {@code null} */
    public String blockReason() { return blockField("reason"); }

    /** @return the ISO 8601 time the block was first seen, or {@code null} */
    public String blockedAt() { return blockField("at"); }

    /** @return the whole {@code routing} object */
    public Map<String, Object> raw() { return data; }

    private String blockField(String key) {
        if (data.get("blocked") instanceof Map<?, ?> block && block.get(key) instanceof String text && !text.isEmpty()) {
            return text;
        }
        return null;
    }
}
