package com.lunixi.sdk.payment;

import java.util.List;

/**
 * Webhook event of a connection (one of the {@code payment.*} events): delivered when the status of one of your
 * connections changes (put into or taken out of maintenance, deactivated, reactivated or deleted), so a
 * {@code STRICT} integration learns about it before a payment is refused.
 */
public final class PaymentConnectionEvents {

    /** Read the data with {@link PaymentConnectionStatusChanged#fromEvent}. */
    public static final String STATUS_CHANGED = "payment.connection.status_changed";

    /** Every event type. */
    public static final List<String> ALL = List.of(STATUS_CHANGED);

    private PaymentConnectionEvents() {
    }
}
