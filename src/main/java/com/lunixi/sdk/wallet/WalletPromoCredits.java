package com.lunixi.sdk.wallet;

import java.util.Map;

import com.lunixi.sdk.http.Envelope;

/**
 * Promo credit: grant a campaign credit to an end user, list and reverse it. Reached as
 * {@code client.wallet().promoCredits()}.
 */
public final class WalletPromoCredits {

    private final WalletInvoker invoker;

    WalletPromoCredits(WalletInvoker invoker) {
        this.invoker = invoker;
    }

    /**
     * Grants promo credit to an end user from a campaign budget. The same externalRef never grants twice
     * ({@code POST /wallet/promo-credits}).
     *
     * @param request {@code programId}, {@code campaignId}, {@code endUserId}, {@code amountMinor},
     *     {@code reasonCode}, {@code externalRef}; optional {@code reasonText}
     * @param idempotencyKey required
     * @return the answer ({@code data})
     */
    public Map<String, Object> grant(Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(invoker.call("grantPromoCredit", Map.of(), null, request, idempotencyKey));
    }

    /**
     * Promo credits ({@code GET /wallet/promo-credits}).
     *
     * @param filters {@code campaignId}, {@code endUserId}, {@code status}, {@code limit}
     * @return the page
     */
    public WalletPage list(Map<String, ?> filters) {
        return new WalletPage(invoker.call("listPromoCredits", Map.of(), filters, null, null));
    }

    /** @return the first page without filters */
    public WalletPage list() {
        return list(Map.of());
    }

    /**
     * Reverses a promo credit ({@code POST /wallet/promo-credits/:promoCreditId/reverse}).
     *
     * @param promoCreditId the promo credit id
     * @param request optional {@code reason}
     * @return the answer ({@code data})
     */
    public Map<String, Object> reverse(String promoCreditId, Map<String, ?> request) {
        return Envelope.data(invoker.call("reversePromoCredit",
                WalletInvoker.path("promoCreditId", promoCreditId), null, request, null));
    }

    /** Same as {@link #reverse(String, Map)} with no fields. */
    public Map<String, Object> reverse(String promoCreditId) {
        return reverse(promoCreditId, Map.of());
    }
}
