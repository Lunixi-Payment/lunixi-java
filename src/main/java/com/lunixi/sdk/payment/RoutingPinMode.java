package com.lunixi.sdk.payment;

import java.util.List;

/** {@code routing.mode}: what happens when the pinned provider or connection cannot take the payment. On a method other than card the provider pin is always strict (the method block's {@code providerCode}); the mode then applies to the connection choice. */
public final class RoutingPinMode {

    /** The gateway's default: the first attempt goes to the target; otherwise normal routing ({@code routing.outcome} {@code FALLBACK} with a {@code reason}). */
    public static final String PREFER = "PREFER";
    /** Only the target: 422 {@code payment.routing.pin_not_eligible} before any bank call; with a {@code credentialId} no failover to another connection. */
    public static final String STRICT = "STRICT";

    /** Both modes. */
    public static final List<String> ALL = List.of(PREFER, STRICT);

    private RoutingPinMode() {
    }
}
