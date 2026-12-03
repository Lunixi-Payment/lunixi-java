package com.lunixi.sdk.payment;

import java.util.List;

/** Error codes of the routing pin. */
public final class RoutingPinErrorCode {

    /** 400: {@code credentialId} is not one of your connections. */
    public static final String CREDENTIAL_UNKNOWN = "payment.routing.credential_unknown";
    /** 400: {@code providerCode} is not connected to your account (the same answer in {@code STRICT} and {@code PREFER}). */
    public static final String PROVIDER_NOT_CONNECTED = "payment.routing.provider_not_connected";
    /** 400: the pin does not fit the request; {@code details.mismatch} is a {@link RoutingPinMismatch} value. */
    public static final String PIN_MISMATCH = "payment.routing.pin_mismatch";
    /** 422 ({@code STRICT}): the target cannot take this payment; {@code details.reason} is a {@link RoutingPinReason}. Nothing was charged. */
    public static final String PIN_NOT_ELIGIBLE = "payment.routing.pin_not_eligible";
    /** 422 ({@code STRICT}): the pin conflicts with a card reward selection bound to another connection. */
    public static final String PIN_CONFLICT = "payment.routing.pin_conflict";
    /** 500: the payment could not be completed; nothing was charged. Retry later. */
    public static final String PIN_VIOLATION = "payment.routing.pin_violation";
    /** 422: the installment quote was made with another pin (or without one); ask for a new quote with the same {@code routing}. */
    public static final String INSTALLMENT_QUOTE_PIN_MISMATCH = "installment.quote.pin_mismatch";

    /** Every code. */
    public static final List<String> ALL = List.of(CREDENTIAL_UNKNOWN, PROVIDER_NOT_CONNECTED, PIN_MISMATCH, PIN_NOT_ELIGIBLE, PIN_CONFLICT, PIN_VIOLATION,
            INSTALLMENT_QUOTE_PIN_MISMATCH);

    private RoutingPinErrorCode() {
    }
}
