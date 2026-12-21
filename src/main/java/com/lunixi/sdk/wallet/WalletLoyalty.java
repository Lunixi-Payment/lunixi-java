package com.lunixi.sdk.wallet;

import java.util.Map;

import com.lunixi.sdk.http.Envelope;

/**
 * Loyalty of an end user: points, points about to expire, tier and distance to the next tier, badges, the
 * points ledger, and converting points into balance on the customer's own wallet account. Permissions
 * {@code wallet:loyalty:read} / {@code wallet:loyalty:redeem}. Reached as {@code client.wallet().loyalty()}.
 */
public final class WalletLoyalty {

    private final WalletInvoker invoker;

    WalletLoyalty(WalletInvoker invoker) {
        this.invoker = invoker;
    }

    /**
     * Points balance per loyalty program with the points expiring soon, tier with {@code nextTier}, and badges
     * ({@code GET /wallet/end-users/:endUserId/loyalty}).
     *
     * @param endUserId the end user id
     * @param filters {@code loyaltyProgramId}, {@code expiringWithinDays} (1-366, default 30)
     * @return the answer ({@code data})
     */
    public Map<String, Object> getSummary(String endUserId, Map<String, ?> filters) {
        return Envelope.data(invoker.call("getLoyaltySummary",
                WalletInvoker.path("endUserId", endUserId), filters, null, null));
    }

    /** Same as {@link #getSummary(String, Map)} without filters. */
    public Map<String, Object> getSummary(String endUserId) {
        return getSummary(endUserId, Map.of());
    }

    /**
     * Points movements, newest first ({@code GET /wallet/end-users/:endUserId/loyalty/ledger}).
     *
     * @param endUserId the end user id
     * @param filters {@code loyaltyProgramId} (required when there are several loyalty programs),
     *     {@code limit} (1-200), {@code cursor}
     * @return the page
     */
    public WalletPage listLedger(String endUserId, Map<String, ?> filters) {
        return new WalletPage(invoker.call("listLoyaltyLedger",
                WalletInvoker.path("endUserId", endUserId), filters, null, null));
    }

    /** Same as {@link #listLedger(String, Map)} without filters. */
    public WalletPage listLedger(String endUserId) {
        return listLedger(endUserId, Map.of());
    }

    /**
     * Converts points into balance on the customer's own wallet account, at the program's rate
     * ({@code POST /wallet/end-users/:endUserId/loyalty/redeem}).
     *
     * @param endUserId the end user id
     * @param request {@code loyaltyProgramId}, {@code walletAccountId}, {@code points} (positive integer string)
     * @param idempotencyKey required
     * @return the answer ({@code data})
     */
    public Map<String, Object> redeem(String endUserId, Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(invoker.call("redeemLoyaltyPoints",
                WalletInvoker.path("endUserId", endUserId), null, request, idempotencyKey));
    }
}
