package com.lunixi.sdk.wallet;

import java.util.Map;

import com.lunixi.sdk.http.Envelope;

/**
 * Leaderboards: standings, periods and period standings of a campaign. Reached as
 * {@code client.wallet().leaderboards()}.
 */
public final class WalletLeaderboards {

    private final WalletInvoker invoker;

    WalletLeaderboards(WalletInvoker invoker) {
        this.invoker = invoker;
    }

    /**
     * The leaderboard of a campaign (current period unless periodId) ({@code GET /wallet/leaderboards/:campaignId}).
     *
     * @param campaignId the campaign id
     * @param filters {@code periodId}, {@code endUserId}
     * @return the answer ({@code data})
     */
    public Map<String, Object> get(String campaignId, Map<String, ?> filters) {
        return Envelope.data(invoker.call("getLeaderboard",
                WalletInvoker.path("campaignId", campaignId), filters, null, null));
    }

    /** @return the answer without filters */
    public Map<String, Object> get(String campaignId) {
        return get(campaignId, Map.of());
    }

    /**
     * The leaderboard periods of a campaign ({@code GET /wallet/campaigns/:campaignId/leaderboard-periods}).
     *
     * @param campaignId the campaign id
     * @param filters {@code limit}
     * @return the page
     */
    public WalletPage listPeriods(String campaignId, Map<String, ?> filters) {
        return new WalletPage(invoker.call("listLeaderboardPeriods",
                WalletInvoker.path("campaignId", campaignId), filters, null, null));
    }

    /** @return the first page without filters */
    public WalletPage listPeriods(String campaignId) {
        return listPeriods(campaignId, Map.of());
    }

    /**
     * The standings of a leaderboard period (afterRank pages)
     * ({@code GET /wallet/leaderboard-periods/:periodId/standings}).
     *
     * @param periodId the period id
     * @param filters {@code afterRank}, {@code limit}
     * @return the page
     */
    public WalletPage listStandings(String periodId, Map<String, ?> filters) {
        return new WalletPage(invoker.call("listLeaderboardStandings",
                WalletInvoker.path("periodId", periodId), filters, null, null));
    }

    /** @return the first page without filters */
    public WalletPage listStandings(String periodId) {
        return listStandings(periodId, Map.of());
    }
}
