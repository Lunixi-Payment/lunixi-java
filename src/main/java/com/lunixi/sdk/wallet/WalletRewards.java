package com.lunixi.sdk.wallet;

import java.util.Map;

import com.lunixi.sdk.http.Envelope;

/**
 * Event rewards: report customer events, read the rewards they earned, export grants. Reached as
 * {@code client.wallet().rewards()}.
 */
public final class WalletRewards {

    private final WalletInvoker invoker;

    WalletRewards(WalletInvoker invoker) {
        this.invoker = invoker;
    }

    /**
     * Reward event types defined for your program ({@code GET /wallet/reward-event-types}).
     *
     * @param filters {@code programId}, {@code status} ({@code ACTIVE}, {@code DISABLED}, {@code ARCHIVED}; all when
     *     omitted)
     * @return the page
     */
    public WalletPage listEventTypes(Map<String, ?> filters) {
        return new WalletPage(invoker.call("listRewardEventTypes", Map.of(), filters, null, null));
    }

    /** @return the first page without filters */
    public WalletPage listEventTypes() {
        return listEventTypes(Map.of());
    }

    /**
     * Reports a customer event that may earn a reward. The same eventId again earns nothing new (replayed: true)
     * ({@code POST /wallet/reward-events}).
     *
     * @param request {@code programId}, {@code eventTypeCode}, {@code eventId}, {@code endUserId},
     *     {@code occurredAt}; optional {@code attributes}, {@code triggeringOperationId}, {@code deviceRef},
     *     {@code attestation}
     * @return the answer ({@code data})
     */
    public Map<String, Object> submitEvent(Map<String, ?> request) {
        return Envelope.data(invoker.call("submitRewardEvent", Map.of(), null, request, null));
    }

    /**
     * Previews which rewards an event would earn; nothing is written ({@code POST /wallet/reward-events/dry-run}).
     *
     * @param request {@code programId}, {@code eventTypeCode}, {@code eventId}, {@code endUserId},
     *     {@code occurredAt}; optional {@code attributes}, {@code triggeringOperationId}, {@code deviceRef},
     *     {@code attestation}
     * @return the answer ({@code data})
     */
    public Map<String, Object> dryRunEvent(Map<String, ?> request) {
        return Envelope.data(invoker.call("dryRunRewardEvent", Map.of(), null, request, null));
    }

    /**
     * Sends the verifier attestation of an event whose type is verified by a signed attestation (written once)
     * ({@code POST /wallet/reward-events/:rewardEventId/attestation}).
     *
     * @param rewardEventId the reward event id
     * @param request {@code attestation}
     * @return the answer ({@code data})
     */
    public Map<String, Object> attestEvent(String rewardEventId, Map<String, ?> request) {
        return Envelope.data(invoker.call("attestRewardEvent",
                WalletInvoker.path("rewardEventId", rewardEventId), null, request, null));
    }

    /**
     * Reported reward events ({@code GET /wallet/reward-events}).
     *
     * @param filters {@code programId}, {@code endUserId}, {@code status}, {@code eventTypeCode}, {@code limit}
     * @return the page
     */
    public WalletPage listEvents(Map<String, ?> filters) {
        return new WalletPage(invoker.call("listRewardEvents", Map.of(), filters, null, null));
    }

    /** @return the first page without filters */
    public WalletPage listEvents() {
        return listEvents(Map.of());
    }

    /**
     * One reward event ({@code GET /wallet/reward-events/:rewardEventId}).
     *
     * @param rewardEventId the reward event id
     * @return the answer ({@code data})
     */
    public Map<String, Object> getEvent(String rewardEventId) {
        return Envelope.data(invoker.call("getRewardEvent", WalletInvoker.path("rewardEventId", rewardEventId)));
    }

    /**
     * Cancels a reward event (its pending rewards are not paid)
     * ({@code POST /wallet/reward-events/:rewardEventId/cancel}).
     *
     * @param rewardEventId the reward event id
     * @param request optional {@code reason}
     * @return the answer ({@code data})
     */
    public Map<String, Object> cancelEvent(String rewardEventId, Map<String, ?> request) {
        return Envelope.data(invoker.call("cancelRewardEvent",
                WalletInvoker.path("rewardEventId", rewardEventId), null, request, null));
    }

    /** Same as {@link #cancelEvent(String, Map)} with no fields. */
    public Map<String, Object> cancelEvent(String rewardEventId) {
        return cancelEvent(rewardEventId, Map.of());
    }

    /**
     * Rewards earned from events ({@code GET /wallet/reward-awards}).
     *
     * @param filters {@code campaignId}, {@code status}, {@code endUserId}, {@code beneficiaryRole}, {@code limit}
     * @return the page
     */
    public WalletPage listAwards(Map<String, ?> filters) {
        return new WalletPage(invoker.call("listRewardAwards", Map.of(), filters, null, null));
    }

    /** @return the first page without filters */
    public WalletPage listAwards() {
        return listAwards(Map.of());
    }

    /**
     * Rewards granted to end users (every source) ({@code GET /wallet/reward-grants}).
     *
     * @param filters {@code campaignId}, {@code endUserId}, {@code status}, {@code sourceKind}, {@code limit}
     * @return the page
     */
    public WalletPage listGrants(Map<String, ?> filters) {
        return new WalletPage(invoker.call("listRewardGrants", Map.of(), filters, null, null));
    }

    /** @return the first page without filters */
    public WalletPage listGrants() {
        return listGrants(Map.of());
    }

    /**
     * Granted rewards as export rows (rows, nextCursor) ({@code GET /wallet/reward-grants/export}).
     *
     * @param filters {@code from}, {@code to}, {@code campaignId}, {@code limit}, {@code cursor}
     * @return the answer ({@code data})
     */
    public Map<String, Object> exportGrants(Map<String, ?> filters) {
        return Envelope.data(invoker.call("exportRewardGrants", Map.of(), filters, null, null));
    }

    /** @return the answer without filters */
    public Map<String, Object> exportGrants() {
        return exportGrants(Map.of());
    }

    /**
     * The unified reward ledger: every reward type (cashback, event, referral, promo credit, coupon, quest,
     * leaderboard, badge) in one stream, oldest first, as rows and nextCursor; amounts are minor-unit strings.
     * Permission {@code wallet:report:read} ({@code GET /wallet/reward-ledger/export}).
     *
     * @param filters {@code from}, {@code to} (window at most 366 days), {@code campaignId}, {@code endUserId},
     *     {@code types} (comma-separated, e.g. {@code CASHBACK,BADGE}), {@code limit} (1-1000), {@code cursor}
     * @return the answer ({@code data})
     */
    public Map<String, Object> exportLedger(Map<String, ?> filters) {
        return Envelope.data(invoker.call("exportRewardLedger", Map.of(), filters, null, null));
    }

    /** @return the answer without filters */
    public Map<String, Object> exportLedger() {
        return exportLedger(Map.of());
    }

    /**
     * What the end user can earn now (campaigns open to them)
     * ({@code GET /wallet/end-users/:endUserId/earn-opportunities}).
     *
     * @param endUserId the end user id
     * @param filters {@code programId}, {@code language} ({@code programId} required)
     * @return the answer ({@code data})
     */
    public Map<String, Object> getEarnOpportunities(String endUserId, Map<String, ?> filters) {
        return Envelope.data(invoker.call("getEarnOpportunities",
                WalletInvoker.path("endUserId", endUserId), filters, null, null));
    }

    /**
     * The end user's reward movements (cashback, event reward, referral, promo credit, coupon, quest, leaderboard),
     * newest first ({@code GET /wallet/end-users/:endUserId/reward-history}). Items carry {@code rewardKind},
     * {@code amountMinor}, {@code asset}, {@code status}, {@code campaignId}, {@code campaignName}, {@code title},
     * {@code description}. Permission {@code wallet:enduser:read}.
     *
     * @param endUserId the end user id
     * @param filters {@code language}, {@code limit} (1-100), {@code cursor}, {@code kinds} (comma-separated, e.g.
     *     {@code CASHBACK,EVENT,REFERRAL}; at most 10)
     * @return the page
     */
    public WalletPage listHistory(String endUserId, Map<String, ?> filters) {
        return new WalletPage(invoker.call("listEndUserRewardHistory",
                WalletInvoker.path("endUserId", endUserId), filters, null, null));
    }

    /** Same as {@link #listHistory(String, Map)} without filters. */
    public WalletPage listHistory(String endUserId) {
        return listHistory(endUserId, Map.of());
    }
}
