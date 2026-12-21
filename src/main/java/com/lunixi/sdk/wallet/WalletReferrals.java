package com.lunixi.sdk.wallet;

import java.util.Map;

import com.lunixi.sdk.http.Envelope;

/**
 * Referrals (invite and earn): referral codes, invites, attaching a referee, funnel and lists. Reached as
 * {@code client.wallet().referrals()}.
 */
public final class WalletReferrals {

    private final WalletInvoker invoker;

    WalletReferrals(WalletInvoker invoker) {
        this.invoker = invoker;
    }

    /**
     * The end user's referral code; created on first call ({@code POST /wallet/end-users/:endUserId/referral-code}).
     *
     * @param endUserId the end user id
     * @return the answer ({@code data})
     */
    public Map<String, Object> getOrCreateCode(String endUserId) {
        return Envelope.data(invoker.call("getOrCreateReferralCode", WalletInvoker.path("endUserId", endUserId)));
    }

    /**
     * Sets a custom referral code for the end user ({@code PUT /wallet/end-users/:endUserId/referral-code}).
     *
     * @param endUserId the end user id
     * @param request {@code referralCode}; optional {@code campaignId}
     * @return the answer ({@code data})
     */
    public Map<String, Object> setCustomCode(String endUserId, Map<String, ?> request) {
        return Envelope.data(invoker.call("setCustomReferralCode",
                WalletInvoker.path("endUserId", endUserId), null, request, null));
    }

    /**
     * The end user's referral summary (code, invites, rewards) ({@code GET /wallet/end-users/:endUserId/referral}).
     * {@code rewardAvailable}: the referral campaign is live and its budget is not used up.
     *
     * @param endUserId the end user id
     * @param filters {@code language}
     * @return the answer ({@code data})
     */
    public Map<String, Object> getSummary(String endUserId, Map<String, ?> filters) {
        return Envelope.data(invoker.call("getEndUserReferral",
                WalletInvoker.path("endUserId", endUserId), filters, null, null));
    }

    /** @return the answer without filters */
    public Map<String, Object> getSummary(String endUserId) {
        return getSummary(endUserId, Map.of());
    }

    /**
     * Invites a phone number on behalf of the end user ({@code POST /wallet/end-users/:endUserId/referral-invites}).
     * With {@code sendSms} true Lunixi sends the invite SMS with the SMS provider your business set up in the panel
     * (none: 422, no invite recorded). The answer carries {@code invite} and {@code smsStatus} ({@code null} without
     * {@code sendSms}, else {@code QUEUED}; the outcome arrives as {@code wallet.referral.invite_sms_sent} /
     * {@code wallet.referral.invite_sms_failed}).
     *
     * @param endUserId the end user id
     * @param request {@code phone}; optional {@code sendSms} (boolean), {@code language} (of the SMS text)
     * @return the answer ({@code data})
     */
    public Map<String, Object> createInvite(String endUserId, Map<String, ?> request) {
        return Envelope.data(invoker.call("createReferralInvite",
                WalletInvoker.path("endUserId", endUserId), null, request, null));
    }

    /**
     * The end user's invites ({@code GET /wallet/end-users/:endUserId/referral-invites}).
     *
     * @param endUserId the end user id
     * @param filters {@code limit}
     * @return the page
     */
    public WalletPage listInvites(String endUserId, Map<String, ?> filters) {
        return new WalletPage(invoker.call("listReferralInvites",
                WalletInvoker.path("endUserId", endUserId), filters, null, null));
    }

    /** @return the first page without filters */
    public WalletPage listInvites(String endUserId) {
        return listInvites(endUserId, Map.of());
    }

    /**
     * Checks a referral code before sign-up (an invalid code says only valid: false)
     * ({@code GET /wallet/referral-codes/:code}).
     *
     * @param code the code
     * @param filters {@code programId}, {@code language} ({@code programId} required)
     * @return the answer ({@code data})
     */
    public Map<String, Object> validateCode(String code, Map<String, ?> filters) {
        return Envelope.data(invoker.call("validateReferralCode",
                WalletInvoker.path("code", code), filters, null, null));
    }

    /**
     * Attaches a new end user (referee) to the referrer, by code or by referrer id
     * ({@code POST /wallet/referrals/attach}).
     *
     * @param request {@code refereeEndUserId}; optional {@code referralCode}, {@code referrerEndUserId},
     *     {@code deviceRef}
     * @return the answer ({@code data})
     */
    public Map<String, Object> attach(Map<String, ?> request) {
        return Envelope.data(invoker.call("attachReferral", Map.of(), null, request, null));
    }

    /**
     * Referral funnel counts ({@code GET /wallet/referrals/funnel}).
     *
     * @param filters {@code programId}, {@code campaignId}, {@code from}, {@code to}
     * @return the answer ({@code data})
     */
    public Map<String, Object> getFunnel(Map<String, ?> filters) {
        return Envelope.data(invoker.call("getReferralFunnel", Map.of(), filters, null, null));
    }

    /** @return the answer without filters */
    public Map<String, Object> getFunnel() {
        return getFunnel(Map.of());
    }

    /**
     * Referrers ranked by referral count ({@code GET /wallet/referrals/top-referrers}).
     *
     * @param filters {@code programId}, {@code campaignId}, {@code from}, {@code to}, {@code limit}
     *     ({@code programId} required)
     * @return the page
     */
    public WalletPage listTopReferrers(Map<String, ?> filters) {
        return new WalletPage(invoker.call("listTopReferrers", Map.of(), filters, null, null));
    }

    /**
     * Referrals ({@code GET /wallet/referrals}).
     *
     * @param filters {@code programId}, {@code campaignId}, {@code status}, {@code reason},
     *     {@code referrerEndUserId}, {@code refereeEndUserId}, {@code from}, {@code to}, {@code cursor}, {@code limit}
     * @return the page
     */
    public WalletPage list(Map<String, ?> filters) {
        return new WalletPage(invoker.call("listReferrals", Map.of(), filters, null, null));
    }

    /** @return the first page without filters */
    public WalletPage list() {
        return list(Map.of());
    }

    /**
     * One referral ({@code GET /wallet/referrals/:referralId}).
     *
     * @param referralId the referral id
     * @return the answer ({@code data})
     */
    public Map<String, Object> get(String referralId) {
        return Envelope.data(invoker.call("getReferral", WalletInvoker.path("referralId", referralId)));
    }
}
