package com.lunixi.sdk.bankconnect;

import java.util.List;

/** Bank account error codes ({@link com.lunixi.sdk.exception.LunixiApiException#code()}) the SDK names. */
public final class BankConnectErrorCode {

    /**
     * 409: the feature is turned off on this connection ({@code details.capability}); transfers and exchange orders
     * answer it when {@code OUTGOING_TRANSFER} or {@code FX_EXCHANGE} is off. Turn it on in the dashboard.
     */
    public static final String CAPABILITY_DISABLED = "bank_connect.capability.disabled";
    /**
     * 409: {@code TRANSACTIONS} cannot be turned off while bank transfer collection is on for the connection's accounts
     * ({@code details.accountIds}); turn the collection off first.
     */
    public static final String CAPABILITY_IN_USE_BY_COLLECTION = "bank_connect.capability.in_use_by_collection";
    /** 409: the connection's provider is no longer available for this bank; change the provider in the dashboard. */
    public static final String PROVIDER_NOT_AVAILABLE = "bank_connect.connection.provider_not_available";

    /** Every code named here. */
    public static final List<String> ALL = List.of(CAPABILITY_DISABLED, CAPABILITY_IN_USE_BY_COLLECTION,
            PROVIDER_NOT_AVAILABLE);

    private BankConnectErrorCode() {
    }
}
