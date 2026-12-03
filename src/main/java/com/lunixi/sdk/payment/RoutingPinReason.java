package com.lunixi.sdk.payment;

import java.util.List;

/** {@code routing.reason} of a {@code FALLBACK} and {@code details.reason} of 422 {@code payment.routing.pin_not_eligible}. The list may grow; treat an unknown value as "not eligible". */
public final class RoutingPinReason {

    public static final String INACTIVE = "INACTIVE";
    public static final String MAINTENANCE = "MAINTENANCE";
    public static final String CAPACITY = "CAPACITY";
    public static final String ENVIRONMENT_MISMATCH = "ENVIRONMENT_MISMATCH";
    public static final String CURRENCY_NOT_SUPPORTED = "CURRENCY_NOT_SUPPORTED";
    public static final String AMOUNT_OUT_OF_RANGE = "AMOUNT_OUT_OF_RANGE";
    public static final String INSTALLMENT_NOT_AUTHORIZED = "INSTALLMENT_NOT_AUTHORIZED";
    public static final String THREE_DS_NOT_SUPPORTED = "THREE_DS_NOT_SUPPORTED";
    public static final String TWO_D_NOT_SUPPORTED = "TWO_D_NOT_SUPPORTED";
    public static final String BANK_NOT_ENABLED = "BANK_NOT_ENABLED";
    /** A card reward selection is bound to another connection ({@code PREFER}: the pin is dropped). */
    public static final String REWARD_BINDING = "REWARD_BINDING";

    /** Every reason known to this SDK version. */
    public static final List<String> ALL = List.of(INACTIVE, MAINTENANCE, CAPACITY, ENVIRONMENT_MISMATCH, CURRENCY_NOT_SUPPORTED, AMOUNT_OUT_OF_RANGE, INSTALLMENT_NOT_AUTHORIZED, THREE_DS_NOT_SUPPORTED, TWO_D_NOT_SUPPORTED, BANK_NOT_ENABLED, REWARD_BINDING);

    private RoutingPinReason() {
    }
}
