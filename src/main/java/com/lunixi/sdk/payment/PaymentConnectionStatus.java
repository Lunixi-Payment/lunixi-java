package com.lunixi.sdk.payment;

import java.util.List;

/**
 * {@code status} of a connection in {@link PaymentConnectionsClient#list()} ({@code ACTIVE}, {@code MAINTENANCE},
 * {@code INACTIVE}) and in the {@code payment.connection.status_changed} event ({@code status},
 * {@code previousStatus}; also {@code DELETED}).
 */
public final class PaymentConnectionStatus {

    public static final String ACTIVE = "ACTIVE";
    /** Listed so you can see why a {@code STRICT} pin to it answers 422. */
    public static final String MAINTENANCE = "MAINTENANCE";
    public static final String INACTIVE = "INACTIVE";
    /** Only in the event: the connection was deleted. A deleted connection is not listed. */
    public static final String DELETED = "DELETED";

    /** Every status. */
    public static final List<String> ALL = List.of(ACTIVE, MAINTENANCE, INACTIVE, DELETED);

    private PaymentConnectionStatus() {
    }
}
