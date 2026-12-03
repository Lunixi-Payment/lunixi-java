package com.lunixi.sdk.payment;

import java.util.List;

/** {@code details.mismatch} of 400 {@code payment.routing.pin_mismatch}: what does not fit. */
public final class RoutingPinMismatch {

    /** The connection ({@code credentialId}) does not belong to {@code routing.providerCode}. */
    public static final String PROVIDER_CREDENTIAL = "PROVIDER_CREDENTIAL";
    /** The method block's {@code providerCode} differs from {@code routing.providerCode}. */
    public static final String BLOCK_PROVIDER = "BLOCK_PROVIDER";
    /** The target does not support this payment method (or none of the checkout's methods). */
    public static final String PAYMENT_METHOD = "PAYMENT_METHOD";
    /** Payment link: the target has no connection in the link's environment ({@code details.environment}). */
    public static final String ENVIRONMENT = "ENVIRONMENT";

    /** Every value. */
    public static final List<String> ALL = List.of(PROVIDER_CREDENTIAL, BLOCK_PROVIDER, PAYMENT_METHOD, ENVIRONMENT);

    private RoutingPinMismatch() {
    }
}
