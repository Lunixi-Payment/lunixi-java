package com.lunixi.sdk.wallet;

import java.util.Map;

import com.lunixi.sdk.http.Envelope;

/**
 * Quests: an end user's quests and quest progress. Reached as {@code client.wallet().quests()}.
 */
public final class WalletQuests {

    private final WalletInvoker invoker;

    WalletQuests(WalletInvoker invoker) {
        this.invoker = invoker;
    }

    /**
     * The end user's quests and their progress ({@code GET /wallet/end-users/:endUserId/quests}).
     *
     * @param endUserId the end user id
     * @param filters {@code programId}, {@code language} ({@code programId} required)
     * @return the page
     */
    public WalletPage listForEndUser(String endUserId, Map<String, ?> filters) {
        return new WalletPage(invoker.call("listEndUserQuests",
                WalletInvoker.path("endUserId", endUserId), filters, null, null));
    }

    /**
     * Quest progress across end users ({@code GET /wallet/quest-progress}).
     *
     * @param filters {@code campaignId}, {@code endUserId}, {@code status}, {@code limit}
     * @return the page
     */
    public WalletPage listProgress(Map<String, ?> filters) {
        return new WalletPage(invoker.call("listQuestProgress", Map.of(), filters, null, null));
    }

    /** @return the first page without filters */
    public WalletPage listProgress() {
        return listProgress(Map.of());
    }
}
