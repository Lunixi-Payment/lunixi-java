package com.lunixi.sdk.payment;

import java.util.List;
import java.util.Map;
import com.lunixi.sdk.internal.ApiClient;
import com.lunixi.sdk.internal.RequestOptions;

/**
 * Your payment provider connections ({@code payments().connections()}): the accounts a payment can be pinned to
 * with {@code routing.credentialId} ({@link RoutingPin}).
 *
 * <p>Call it when you set up your integration, not before each payment: a connection's {@code credentialId} does
 * not change for its lifetime, so keep it in your configuration (for example one connection for blocked settlement
 * and one for next-day settlement). A pin with {@code providerCode} only needs no listing.
 */
public final class PaymentConnectionsClient {
    /** Fields of one row of {@code GET /payments/connections}. Secrets and provider-side account numbers are never returned. */
    public static final List<String> FIELDS = List.of("credentialId", "providerCode", "providerName", "displayName",
            "paymentMethods", "environment", "status", "supports2D", "supports3DS", "installment", "currencies");
    /** Options of {@link #list(String)}. */
    public static final List<String> OPTIONS = List.of("paymentMethod");

    private final ApiClient api;

    PaymentConnectionsClient(ApiClient api) { this.api = api; }

    /**
     * Every connection ({@code GET /api/v1/payments/connections}, signed, server only).
     *
     * @return the gateway envelope, {@code data: { connections: [...] }} ({@link #FIELDS}), ordered by
     *     {@code providerCode}, then {@code displayName}; connections in maintenance and inactive ones are listed
     *     too ({@link PaymentConnectionStatus}), deleted ones are not
     */
    public Map<String, Object> list() { return list(null); }

    /**
     * The connections of one payment method; {@code QR} is sent as {@code QR_CODE} and an unknown code is a 400
     * {@code payment.method.unknown}.
     *
     * @param paymentMethod a method code such as {@link PaymentMethod#CARD}, or {@code null} for all
     * @return the gateway envelope
     */
    public Map<String, Object> list(String paymentMethod) {
        RequestOptions.Builder options = RequestOptions.builder().stepUp(true);
        if (paymentMethod != null) { options.query("paymentMethod", PaymentMethod.normalize(paymentMethod)); }
        return api.request("GET", "/api/v1/payments/connections", null, options.build());
    }
}
