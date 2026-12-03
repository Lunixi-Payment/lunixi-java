package com.lunixi.sdk.payment;

import java.util.List;

/** {@code routing.outcome} of a pinned payment's response, detail and webhooks. */
public final class RoutingPinOutcome {

    /** The payment went to the pinned target. */
    public static final String APPLIED = "APPLIED";
    /** {@code PREFER} only: the target could not take the payment; the platform routed it (see {@code reason}). */
    public static final String FALLBACK = "FALLBACK";

    /** Both outcomes. */
    public static final List<String> ALL = List.of(APPLIED, FALLBACK);

    private RoutingPinOutcome() {
    }
}
