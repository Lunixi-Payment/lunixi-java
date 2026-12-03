package com.lunixi.sdk.payment;

import java.util.List;

/** {@code environment} of a connection. */
public final class PaymentConnectionEnvironment {

    public static final String LIVE = "LIVE";
    public static final String TEST = "TEST";

    /** Both environments. */
    public static final List<String> ALL = List.of(LIVE, TEST);

    private PaymentConnectionEnvironment() {
    }
}
