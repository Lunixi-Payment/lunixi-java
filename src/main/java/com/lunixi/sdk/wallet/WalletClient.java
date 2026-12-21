package com.lunixi.sdk.wallet;

import java.util.Map;

import com.lunixi.sdk.http.Envelope;
import com.lunixi.sdk.internal.ApiClient;

/**
 * Wallet ({@code /api/v1/wallet/*}): the merchant server-to-server surface of the closed-loop wallet,
 * {@code client.wallet()}.
 *
 * <p>Every route is authenticated by the API key's per-request Ed25519 signature, so every call is sent signed,
 * reads included; the merchant, its programs and its end users come from the signing key. The key also needs the
 * {@code WALLET_SERVICE} product (403 {@code PRODUCT_NOT_ENABLED} otherwise) and the wallet permission behind the
 * route (403 {@code WALLET_INSUFFICIENT_SCOPE} otherwise): {@code wallet:*:read} for reads,
 * {@code wallet:program|enduser|limit|fee:manage} for set-up, {@code wallet:operation:intervene} for moving money
 * inside the wallet, {@code wallet:bank-payout:operate} for IBAN transfers and bank withdrawals,
 * {@code wallet:qr:manage}, {@code wallet:bulk:create}, {@code wallet:bulk:approve},
 * {@code wallet:enduser:kyc-override} for the KYC level.
 *
 * <p>Calls are checked against {@link WalletRoutes} before sending: an unknown body field or filter, a missing
 * required field, an amount that is not a minor-unit digit string ({@code "12550"} = 125.50 TRY) or a missing
 * {@code Idempotency-Key} throws {@link com.lunixi.sdk.exception.ConfigurationException}. A call that moves money for
 * an end user names that end user ({@code endUserId}, {@code buyerEndUserId}); the source account must belong to
 * them or the answer is 404 {@code WALLET_NOT_FOUND}.
 *
 * <p>Single answers are the envelope's {@code data}; list calls return a {@link WalletPage}.
 *
 * <p>Customer sessions: {@link #customerSessions()} opens a merchant-vouched session for an end user created with
 * {@code customerContact} (permission {@code wallet:customer-session:create}); {@link #portal(String,
 * WalletCustomerTokenStore)} then calls the customer's own portal routes with that session.
 */
public final class WalletClient {

    private final WalletInvoker invoker;
    private final WalletPrograms programs;
    private final WalletEndUsers endUsers;
    private final WalletAccounts wallets;
    private final WalletDeposits deposits;
    private final WalletCorporate corporate;
    private final WalletFees fees;
    private final WalletTransfers transfers;
    private final WalletWithdrawals withdrawals;
    private final WalletOperations operations;
    private final WalletTopups topups;
    private final WalletPayments payments;
    private final WalletQr qr;
    private final WalletBulkPayouts bulkPayouts;
    private final WalletRewards rewards;
    private final WalletPromoCredits promoCredits;
    private final WalletSegments segments;
    private final WalletLoyalty loyalty;
    private final WalletReferrals referrals;
    private final WalletCoupons coupons;
    private final WalletQuests quests;
    private final WalletLeaderboards leaderboards;
    private final WalletCampaigns campaigns;
    private final WalletCustomerSessions customerSessions;
    private final ApiClient api;
    private final WalletCustomerTokens customerTokens;

    /**
     * @param api the gateway client
     */
    public WalletClient(ApiClient api) {
        this.api = api;
        this.invoker = new WalletInvoker(api);
        this.programs = new WalletPrograms(invoker);
        this.endUsers = new WalletEndUsers(invoker);
        this.wallets = new WalletAccounts(invoker);
        this.deposits = new WalletDeposits(invoker);
        this.corporate = new WalletCorporate(invoker);
        this.fees = new WalletFees(invoker);
        this.transfers = new WalletTransfers(invoker);
        this.withdrawals = new WalletWithdrawals(invoker);
        this.operations = new WalletOperations(invoker);
        this.topups = new WalletTopups(invoker);
        this.payments = new WalletPayments(invoker);
        this.qr = new WalletQr(invoker);
        this.bulkPayouts = new WalletBulkPayouts(invoker);
        this.rewards = new WalletRewards(invoker);
        this.promoCredits = new WalletPromoCredits(invoker);
        this.segments = new WalletSegments(invoker);
        this.loyalty = new WalletLoyalty(invoker);
        this.referrals = new WalletReferrals(invoker);
        this.coupons = new WalletCoupons(invoker);
        this.quests = new WalletQuests(invoker);
        this.leaderboards = new WalletLeaderboards(invoker);
        this.campaigns = new WalletCampaigns(invoker);
        this.customerSessions = new WalletCustomerSessions(invoker);
        // One refresher per client: the single-flight lock is per customer across every portal client this
        // LunixiClient hands out.
        this.customerTokens = new WalletCustomerTokens(customerSessions::refreshUntyped);
    }

    /**
     * Checks that the key reaches the wallet: signature, product and a {@code wallet:*:manage} permission
     * ({@code GET /wallet/ping}).
     *
     * @return the answer ({@code data})
     */
    public Map<String, Object> ping() {
        return Envelope.data(invoker.call("ping", Map.of()));
    }

    /** @return the merchant's wallet programs */
    public WalletPrograms programs() {
        return programs;
    }

    /** @return end users, their balances, KYC level and limits */
    public WalletEndUsers endUsers() {
        return endUsers;
    }

    /** @return wallets and their currency accounts */
    public WalletAccounts wallets() {
        return wallets;
    }

    /** @return top-ups by bank transfer */
    public WalletDeposits deposits() {
        return deposits;
    }

    /** @return corporate accounts and their employees */
    public WalletCorporate corporate() {
        return corporate;
    }

    /** @return fee quotes */
    public WalletFees fees() {
        return fees;
    }

    /** @return wallet-to-wallet transfers and transfers to an IBAN */
    public WalletTransfers transfers() {
        return transfers;
    }

    /** @return withdrawals to the end user's own bank account */
    public WalletWithdrawals withdrawals() {
        return withdrawals;
    }

    /** @return operations and receipts */
    public WalletOperations operations() {
        return operations;
    }

    /** @return card and agent top-ups */
    public WalletTopups topups() {
        return topups;
    }

    /** @return payments from the end user to the merchant */
    public WalletPayments payments() {
        return payments;
    }

    /** @return QR codes */
    public WalletQr qr() {
        return qr;
    }

    /** @return bulk payouts */
    public WalletBulkPayouts bulkPayouts() {
        return bulkPayouts;
    }

    /** @return event rewards */
    public WalletRewards rewards() {
        return rewards;
    }

    /** @return promo credit */
    public WalletPromoCredits promoCredits() {
        return promoCredits;
    }

    /** @return customer groups (segments) */
    public WalletSegments segments() {
        return segments;
    }

    /** @return loyalty of an end user (summary, points ledger, redeem) */
    public WalletLoyalty loyalty() {
        return loyalty;
    }

    /** @return referrals (invite and earn) */
    public WalletReferrals referrals() {
        return referrals;
    }

    /** @return coupons */
    public WalletCoupons coupons() {
        return coupons;
    }

    /** @return quests */
    public WalletQuests quests() {
        return quests;
    }

    /** @return leaderboards */
    public WalletLeaderboards leaderboards() {
        return leaderboards;
    }

    /** @return campaigns through the API (permission wallet:campaign:api) */
    public WalletCampaigns campaigns() {
        return campaigns;
    }

    /** @return the merchant-vouched customer session (start, resend, complete, refresh, revoke) */
    public WalletCustomerSessions customerSessions() {
        return customerSessions;
    }

    /** Same as {@link #portal(String, WalletCustomerTokenStore, int)} with a 30-second refresh margin. */
    public WalletPortalClient portal(String customerKey, WalletCustomerTokenStore tokenStore) {
        return portal(customerKey, tokenStore, WalletPortalClient.DEFAULT_REFRESH_SKEW_SECONDS);
    }

    /**
     * The customer's own portal routes ({@code /api/portal/v1/wallet/me/*}) with a merchant-vouched session. Every
     * call carries {@code Authorization: Bearer <accessToken>} and the Ed25519 signature of this client's key (the key
     * that opened the session). The access token is refreshed when it is about to expire or the gateway reports it
     * expired, one refresh at a time per customer.
     *
     * @param customerKey        names the customer in {@code tokenStore} (for example
     *                           {@code programId + ":" + externalCustomerId}), at most 512 characters
     * @param tokenStore         keeps the session tokens (encrypted at rest by you)
     * @param refreshSkewSeconds refresh when the access token expires within this many seconds (0–600)
     * @return the portal client
     */
    public WalletPortalClient portal(String customerKey, WalletCustomerTokenStore tokenStore, int refreshSkewSeconds) {
        return new WalletPortalClient(api, customerTokens, customerKey, tokenStore, refreshSkewSeconds);
    }

    /**
     * {@link #portal(String, WalletCustomerTokenStore, int)} that also sends {@code X-Lunixi-End-User-Ip} on every
     * portal call (a signal for 3-D Secure and fraud checks, never signed).
     *
     * @param customerKey        names the customer in {@code tokenStore}
     * @param tokenStore         keeps the session tokens
     * @param refreshSkewSeconds refresh margin (0–600)
     * @param endUserIp          the customer's IP as your server saw it (IPv4 or IPv6), or {@code null}
     * @return the portal client
     */
    public WalletPortalClient portal(String customerKey, WalletCustomerTokenStore tokenStore, int refreshSkewSeconds,
                                     String endUserIp) {
        return new WalletPortalClient(api, customerTokens, customerKey, tokenStore, refreshSkewSeconds, endUserIp);
    }
}
