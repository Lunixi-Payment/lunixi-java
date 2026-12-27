package com.lunixi.sdk.wallet;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import com.lunixi.sdk.exception.ConfigurationException;
import com.lunixi.sdk.exception.LunixiApiException;
import com.lunixi.sdk.exception.WalletCustomerSessionException;
import com.lunixi.sdk.http.Envelope;
import com.lunixi.sdk.http.Route;
import com.lunixi.sdk.internal.ApiClient;
import com.lunixi.sdk.internal.CursorPages;
import com.lunixi.sdk.internal.RequestOptions;
import com.lunixi.sdk.wallet.WalletValues.CustomerSessionErrorCode;

/**
 * The customer's own wallet routes ({@code /api/portal/v1/wallet/me/*} and the wallet e-mail change,
 * {@code /api/portal/v1/wallet/auth/email-change*}) with the merchant-vouched session stored under
 * {@link #customerKey()} ({@code client.wallet().portal(customerKey, tokenStore)}).
 *
 * <p>Every call sends {@code Authorization: Bearer <accessToken>} and the Ed25519 signature of this client's key; the
 * merchant access token is never sent. The access token is refreshed when it expires within
 * {@code refreshSkewSeconds} (default 30) or when the gateway answers {@code 401 AUTH_CUSTOMER_SESSION_INVALID} (the
 * request is then sent once more with the new token: it was refused before any work was done).
 *
 * <p>Errors: {@link com.lunixi.sdk.exception.WalletCustomerSessionExpiredException} /
 * {@link com.lunixi.sdk.exception.WalletCustomerRefreshReusedException} ({@code sessionEnded}: the stored tokens are
 * deleted; start a new session), {@link com.lunixi.sdk.exception.WalletCustomerSessionBindingException} (signed with
 * another key than the one that opened the session), otherwise the gateway's {@link LunixiApiException}. Every call
 * is checked against {@link WalletPortalRoutes} before sending ({@link ConfigurationException}).
 *
 * <p>Money moves in two steps as on the merchant API: {@link #initiateW2W} / {@link #payQr} return
 * {@code {operationId, integrityHash, nonce, otpRequired, stepUpRequired, …}}; when a step-up is required,
 * {@link #startOperationStepUp} sends a code bound to the operation and {@link #verifyOperationStepUp} returns the
 * single-use {@code trustedActionToken} for {@link #completeW2W} / {@link #completeQrPay}.
 *
 * <p>{@link #endUserIp()} (optional, {@link #withEndUserIp(String)} or
 * {@code client.wallet().portal(customerKey, tokenStore, refreshSkewSeconds, endUserIp)}): the customer's IP as your
 * server saw it (IPv4 or IPv6), sent on every portal call as {@code X-Lunixi-End-User-Ip} — a signal for 3-D Secure
 * and fraud checks, never signed.
 */
public final class WalletPortalClient {

    /** The default refresh margin: the access token is refreshed when it expires within 30 seconds. */
    public static final int DEFAULT_REFRESH_SKEW_SECONDS = 30;
    private static final int CUSTOMER_KEY_MAX = 512;

    private final ApiClient api;
    private final WalletCustomerTokens tokens;
    private final WalletCustomerTokenStore store;
    private final String customerKey;
    private final int refreshSkewSeconds;
    private final String endUserIp;

    WalletPortalClient(ApiClient api, WalletCustomerTokens tokens, String customerKey,
                       WalletCustomerTokenStore tokenStore, int refreshSkewSeconds) {
        this(api, tokens, customerKey, tokenStore, refreshSkewSeconds, null);
    }

    WalletPortalClient(ApiClient api, WalletCustomerTokens tokens, String customerKey,
                       WalletCustomerTokenStore tokenStore, int refreshSkewSeconds, String endUserIp) {
        if (customerKey == null || customerKey.isBlank() || customerKey.length() > CUSTOMER_KEY_MAX) {
            throw new ConfigurationException("customerKey must be a non-empty string of at most " + CUSTOMER_KEY_MAX
                    + " characters.");
        }
        if (tokenStore == null) {
            throw new ConfigurationException("tokenStore is required (get, set and delete of the session record).");
        }
        if (refreshSkewSeconds < 0 || refreshSkewSeconds > 600) {
            throw new ConfigurationException("refreshSkewSeconds must be an integer 0-600.");
        }
        this.api = api;
        this.tokens = tokens;
        this.store = tokenStore;
        this.customerKey = customerKey;
        this.refreshSkewSeconds = refreshSkewSeconds;
        this.endUserIp = endUserIp == null ? null : WalletChecks.requireEndUserIp(endUserIp);
    }

    /**
     * The same portal client (same customer, store and refresh margin) that sends {@code X-Lunixi-End-User-Ip} on
     * every call.
     *
     * @param endUserIp the customer's IP as your server saw it (IPv4 or IPv6), or {@code null} to send none
     * @return a new portal client
     * @throws ConfigurationException when the value is not an IPv4 or IPv6 address
     */
    public WalletPortalClient withEndUserIp(String endUserIp) {
        return new WalletPortalClient(api, tokens, customerKey, store, refreshSkewSeconds, endUserIp);
    }

    /** @return the {@code X-Lunixi-End-User-Ip} sent on every call, or {@code null} */
    public String endUserIp() {
        return endUserIp;
    }

    /** @return the key of the customer in the token store */
    public String customerKey() {
        return customerKey;
    }

    /** @return the refresh margin in seconds */
    public int refreshSkewSeconds() {
        return refreshSkewSeconds;
    }

    // ── Session record ─────────────────────────────────────────────────────

    /**
     * Stores the answer of {@code customerSessions().complete(...)} (or of a refresh you made yourself).
     *
     * @param issued the answer ({@code data}: {@code accessToken}, {@code refreshToken}, {@code sessionId},
     *               {@code expiresIn}, {@code refreshExpiresAt})
     * @return {@code {sessionId, expiresAt, refreshExpiresAt}} (epoch seconds)
     * @throws LunixiApiException when the answer carries no customer tokens
     */
    public Map<String, Object> saveSession(Map<String, ?> issued) {
        WalletCustomerSessionRecord record = tokens.save(customerKey, store, issued);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("sessionId", record.sessionId());
        out.put("expiresAt", record.expiresAt());
        out.put("refreshExpiresAt", record.refreshExpiresAt());
        return Collections.unmodifiableMap(out);
    }

    /** @return {@code true} when a session is stored whose refresh token has not expired */
    public boolean hasSession() {
        Optional<WalletCustomerSessionRecord> record = store.get(customerKey);
        return record != null && record.isPresent()
                && record.get().refreshExpiresAt() > System.currentTimeMillis() / 1000L;
    }

    /**
     * Deletes the stored tokens (your logout). It does not revoke anything at the gateway; revoke this installation's
     * access with {@code client.wallet().customerSessions().revoke(...)}.
     */
    public void forgetSession() {
        store.delete(customerKey);
    }

    // ── Account ────────────────────────────────────────────────────────────

    /** @return identity, program and wallet provisioning state */
    public Map<String, Object> getMe() {
        return Envelope.data(send("getMe", Map.of(), null, null, null));
    }

    /** @return the balances */
    public Map<String, Object> getBalances() {
        return Envelope.data(send("getBalances", Map.of(), null, null, null));
    }

    /** @return the wallets and their accounts */
    public Map<String, Object> listWallets() {
        return Envelope.data(send("listWallets", Map.of(), null, null, null));
    }

    /** @return limit usage, all operation types */
    public Map<String, Object> getLimits() {
        return getLimits(Map.of());
    }

    /**
     * @param filters {@code operationType}, {@code currency}
     * @return limit usage
     */
    public Map<String, Object> getLimits(Map<String, ?> filters) {
        return Envelope.data(send("getLimits", Map.of(), filters, null, null));
    }

    /** @return current and effective KYC level and what each level unlocks */
    public Map<String, Object> getKycLevel() {
        return Envelope.data(send("getKycLevel", Map.of(), null, null, null));
    }

    // ── Operations ─────────────────────────────────────────────────────────

    /**
     * @param filters {@code operationType}, {@code createdFrom}, {@code createdTo}, {@code search}, {@code statuses}
     *                (a list or comma-separated), {@code walletAccountId}, {@code status}, {@code limit},
     *                {@code cursor}
     * @return the page
     */
    public WalletPage listOperations(Map<String, ?> filters) {
        return new WalletPage(send("listOperations", Map.of(), filters == null ? Map.of() : filters, null, null));
    }

    /** Every operation matching the filters, following the cursors. */
    public Iterable<Map<String, Object>> iterateOperations(Map<String, ?> filters) {
        return CursorPages.iterate(filters, this::listOperations, WalletPage::items,
                page -> page.nextCursor().orElse(null));
    }

    /** @return {@code {operation, history}} */
    public Map<String, Object> getOperation(String operationId) {
        return Envelope.data(send("getOperation", WalletInvoker.path("operationId", operationId), null, null, null));
    }

    /** @return the operation's receipt */
    public Map<String, Object> getOperationReceipt(String operationId) {
        return Envelope.data(send("getOperationReceipt", WalletInvoker.path("operationId", operationId), null, null,
                null));
    }

    // ── Top-up ─────────────────────────────────────────────────────────────

    /**
     * Card top-up into one of the customer's accounts. Render the answer's form or follow its 3-D Secure redirect;
     * the wallet is credited when the card payment completes.
     *
     * @param request        {@code creditWalletAccountId}, {@code amount}, {@code currency}; optional
     *                       {@code fundingCardId}, {@code returnUrl}, {@code buyer}, {@code billingAddress},
     *                       {@code shippingAddress}
     * @param idempotencyKey required
     * @return the answer ({@code data})
     */
    public Map<String, Object> startCardTopup(Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(send("startCardTopup", Map.of(), null, request, idempotencyKey));
    }

    /** @return {@code {operation, history}} of a top-up */
    public Map<String, Object> getTopup(String operationId) {
        return Envelope.data(send("getTopup", WalletInvoker.path("operationId", operationId), null, null, null));
    }

    // ── Wallet-to-wallet transfer ──────────────────────────────────────────

    /** @return the quote of a wallet-to-wallet transfer */
    public Map<String, Object> quoteW2W(Map<String, ?> request) {
        return Envelope.data(send("quoteW2W", Map.of(), null, request, null));
    }

    /** Reserves the limit; {@code idempotencyKey} is required. */
    public Map<String, Object> initiateW2W(Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(send("initiateW2W", Map.of(), null, request, idempotencyKey));
    }

    /**
     * @param request        {@code integrityHash} and {@code nonce} from {@link #initiateW2W}, plus {@code otpCode}
     *                       and/or {@code trustedActionToken}
     * @param idempotencyKey required
     */
    public Map<String, Object> completeW2W(String operationId, Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(send("completeW2W", WalletInvoker.path("operationId", operationId), null, request,
                idempotencyKey));
    }

    // ── Step-up (wallet password + operation code) ─────────────────────────

    /**
     * Checks the wallet password and sends a code bound to the operation (its amount and beneficiary). Answer:
     * {@code {requiresOtp, otpPurpose, otpChallengeId, otpExpiresAt, otpCodeLength, otpResendAvailableAt,
     * destinationMasked}}.
     *
     * @param request        {@code password}; optional {@code locale}
     * @param idempotencyKey required: 8–100 of {@code [A-Za-z0-9_-]}
     */
    public Map<String, Object> startOperationStepUp(String operationId, Map<String, ?> request,
                                                    String idempotencyKey) {
        return Envelope.data(send("startOperationStepUp", WalletInvoker.path("operationId", operationId), null,
                request, idempotencyKey));
    }

    /**
     * @param request {@code challengeId}, {@code code} (6–10 digits)
     * @return {@code {operationId, trustedActionToken, expiresAt}}: the token is single-use and short-lived
     */
    public Map<String, Object> verifyOperationStepUp(String operationId, Map<String, ?> request) {
        return Envelope.data(send("verifyOperationStepUp", WalletInvoker.path("operationId", operationId), null,
                request, null));
    }

    // ── QR payment ─────────────────────────────────────────────────────────

    /**
     * Instant discount offer for a scanned merchant DYNAMIC QR ({@code POST /me/qr/pay/price}; a printed static QR is
     * refused). Same answer as the merchant's basket pricing: {@code quoteId}, {@code currency}, {@code amount},
     * {@code discountTotal}, {@code payableAmount}, {@code expiresAt}, {@code discounts}. Pass {@code quoteId} to
     * {@link #payQr} as {@code priceQuoteId}.
     *
     * @param request {@code payload} (at most 2048), {@code sourceWalletAccountId} (uuid)
     * @return the offer ({@code data})
     */
    public Map<String, Object> priceQrPay(Map<String, ?> request) {
        return Envelope.data(send("priceQrPay", Map.of(), null, request, null));
    }

    /**
     * Pays a scanned QR ({@code payload}, {@code sourceWalletAccountId}; {@code amount} only for a static QR;
     * optional {@code locale}, {@code priceQuoteId} from {@link #priceQrPay}, at most 128).
     */
    public Map<String, Object> payQr(Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(send("payQr", Map.of(), null, request, idempotencyKey));
    }

    /** {@code operationId}, {@code integrityHash}, {@code nonce} from {@link #payQr}, plus the OTP or the token. */
    public Map<String, Object> completeQrPay(String qrId, Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(send("completeQrPay", WalletInvoker.path("qrId", qrId), null, request, idempotencyKey));
    }

    // ── Payment code (shown at the till) ───────────────────────────────────

    /** The plain code is only in this answer; a new code revokes the previous one. */
    public Map<String, Object> mintPaymentCode(String currency) {
        return Envelope.data(send("mintPaymentCode", Map.of(), null, WalletInvoker.compact("currency", currency),
                null));
    }

    /** Revokes the customer's payment code. */
    public Map<String, Object> revokePaymentCode() {
        return Envelope.data(send("revokePaymentCode", Map.of(), null, null, null));
    }

    // ── Loyalty, cashback, tier ────────────────────────────────────────────

    /** @return the loyalty programs */
    public Map<String, Object> listLoyaltyPrograms() {
        return Envelope.data(send("listLoyaltyPrograms", Map.of(), null, null, null));
    }

    /** @return the loyalty balance of a program */
    public Map<String, Object> getLoyaltyBalance(String loyaltyProgramId) {
        return getLoyaltyBalance(loyaltyProgramId, null);
    }

    /** @return the loyalty balance of a program, with up to {@code lotLimit} lots (1–500) */
    public Map<String, Object> getLoyaltyBalance(String loyaltyProgramId, Integer lotLimit) {
        return Envelope.data(send("getLoyaltyBalance", Map.of(), WalletInvoker.compact("loyaltyProgramId",
                loyaltyProgramId, "lotLimit", lotLimit), null, null));
    }

    /** @return the loyalty history of a program, up to {@code limit} rows (1–200; {@code null}: the default) */
    public Map<String, Object> getLoyaltyHistory(String loyaltyProgramId, Integer limit) {
        return Envelope.data(send("getLoyaltyHistory", Map.of(), WalletInvoker.compact("loyaltyProgramId",
                loyaltyProgramId, "limit", limit), null, null));
    }

    /**
     * Redeems points into a wallet account. The key (8–128 characters) is required and travels in the body
     * ({@code idempotencyKey}), not as a header.
     *
     * @param request        {@code loyaltyProgramId}, {@code walletAccountId}, {@code points} (a digit string)
     * @param idempotencyKey required
     */
    public Map<String, Object> redeemLoyaltyPoints(Map<String, ?> request, String idempotencyKey) {
        String key = WalletChecks.requireIdempotencyKey("redeemLoyaltyPoints", idempotencyKey, null);
        Map<String, Object> body = new LinkedHashMap<>(request == null ? Map.of() : request);
        if (body.containsKey("idempotencyKey")) {
            throw new ConfigurationException("redeemLoyaltyPoints takes its key as the idempotencyKey argument, not "
                    + "in the request.");
        }
        body.put("idempotencyKey", key);
        return Envelope.data(send("redeemLoyaltyPoints", Map.of(), null, body, null));
    }

    /** @return the cashback summary */
    public Map<String, Object> getCashback(Integer limit) {
        return Envelope.data(send("getCashback", Map.of(), WalletInvoker.compact("limit", limit), null, null));
    }

    /** @return the customer's tier */
    public Map<String, Object> getTier() {
        return Envelope.data(send("getTier", Map.of(), null, null, null));
    }

    // ── Phone verification (SMS) ───────────────────────────────────────────

    /**
     * Sends a code by SMS to the identity's phone. Answer: {@code {phoneVerified: false, challengeId,
     * destinationMasked, deliveryChannel: "SMS", expiresAt, codeLength, resendAvailableAt}}, or
     * {@code {phoneVerified: true, phoneVerifiedAt}} when it is already verified (no code is sent). 503
     * {@code AUTH_OTP_CHANNEL_UNAVAILABLE} while the SMS channel is off.
     *
     * @param request        optional {@code locale}; {@code null} or empty sends {@code {}} (signed)
     * @param idempotencyKey optional: 16–64 of {@code [A-Za-z0-9_-]}, or {@code null}
     */
    public Map<String, Object> startPhoneVerification(Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(send("startPhoneVerification", Map.of(), null, request == null ? Map.of() : request,
                idempotencyKey));
    }

    /**
     * Confirms the phone with the SMS code. Only the session that started it can complete it.
     *
     * @param request {@code challengeId}, {@code code} (4–10 digits)
     * @return {@code {phoneVerified: true, phoneVerifiedAt}}
     */
    public Map<String, Object> completePhoneVerification(Map<String, ?> request) {
        return Envelope.data(send("completePhoneVerification", Map.of(), null, request, null));
    }

    // ── Wallet e-mail change ───────────────────────────────────────────────

    /**
     * Starts changing the wallet's e-mail address (the address codes go to): the wallet password is checked and a
     * code goes to the CURRENT address. Answer: {@code {changeId, phase: "CURRENT", targetMasked, destinationMasked,
     * otpChallengeId, otpExpiresAt, otpCodeLength, otpResendAvailableAt, expiresAt, reauthRequired}}.
     *
     * @param request        {@code newEmail} (at most 160), {@code password} (the wallet password, 1–256); optional
     *                       {@code locale}
     * @param idempotencyKey required: 16–64 of {@code [A-Za-z0-9_-]}; a repeated start with the same key is the same
     *                       request
     */
    public Map<String, Object> startEmailChange(Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(send("startEmailChange", Map.of(), null, request, idempotencyKey));
    }

    /** @return the change request: {@code changeId}, {@code phase} (CURRENT, NEW, COMPLETED, CANCELLED, EXPIRED) */
    public Map<String, Object> getEmailChange(String changeId) {
        return Envelope.data(send("getEmailChange", WalletInvoker.path("changeId", changeId), null, null, null));
    }

    /**
     * Sends the code of the current phase again.
     *
     * @param request optional {@code locale}; {@code null} sends {@code {}} (signed)
     */
    public Map<String, Object> resendEmailChange(String changeId, Map<String, ?> request) {
        return Envelope.data(send("resendEmailChange", WalletInvoker.path("changeId", changeId), null,
                request == null ? Map.of() : request, null));
    }

    /**
     * The code sent to the current address; then a code goes to the new address ({@code phase: NEW}).
     *
     * @param request {@code code} (6–10 digits); optional {@code locale}
     */
    public Map<String, Object> verifyCurrentEmailChange(String changeId, Map<String, ?> request) {
        return Envelope.data(send("verifyCurrentEmailChange", WalletInvoker.path("changeId", changeId), null, request,
                null));
    }

    /**
     * The code sent to the new address. On success the answer carries {@code reauthRequired: true}: the platform
     * ends the customer's sessions, so the stored tokens are deleted here and the customer signs in again (codes now
     * go to the new address).
     *
     * @param request {@code code} (6–10 digits); optional {@code locale}
     */
    public Map<String, Object> completeEmailChange(String changeId, Map<String, ?> request) {
        Map<String, Object> answer = Envelope.data(send("completeEmailChange", WalletInvoker.path("changeId",
                changeId), null, request, null));
        if (answer != null && Boolean.TRUE.equals(answer.get("reauthRequired"))) {
            store.delete(customerKey);
        }
        return answer;
    }

    // ── the caller ─────────────────────────────────────────────────────────

    /**
     * Sends one portal route with the customer's bearer token and the client's signature, checked before sending. A
     * {@code 401 AUTH_CUSTOMER_SESSION_INVALID} (access token expired or rotated elsewhere) refreshes once and
     * re-sends; if the fresh token is refused too, the session was revoked: the record is deleted.
     */
    Map<String, Object> send(String routeName, Map<String, String> path, Map<String, ?> query, Map<String, ?> body,
                             String idempotencyKey) {
        Route route = WalletPortalRoutes.route(routeName);
        WalletRouteChecks checks = WalletPortalRoutes.checks(routeName);
        String filled = route.fill(path);
        Map<String, String> pickedQuery = query == null ? Map.of()
                : WalletChecks.pickQuery(routeName, route, checks, query);
        if (query == null && !checks.requiredQuery().isEmpty()) {
            throw new ConfigurationException(routeName + " requires " + String.join(", ", checks.requiredQuery())
                    + ".");
        }
        Object payload = "POST".equals(route.method()) && route.hasFieldList()
                ? WalletChecks.checkBody(routeName, route, checks, body, WalletPortalRoutes.AMOUNT_FIELDS)
                : null;
        String key = null;
        if (route.idempotencyKey()) {
            key = WalletChecks.requireIdempotencyKey(routeName, idempotencyKey, checks.keyPattern());
        } else if (idempotencyKey != null) {
            if (route.keyRule() != Route.KeyRule.OPTIONAL) {
                throw new ConfigurationException(routeName + " does not take an Idempotency-Key.");
            }
            key = WalletChecks.requireIdempotencyKey(routeName, idempotencyKey, checks.keyPattern());
        }

        String token = tokens.accessToken(customerKey, store, refreshSkewSeconds);
        for (int attempt = 0; ; attempt++) {
            RequestOptions.Builder options = RequestOptions.builder().stepUp(true).bearer(token).idempotencyKey(key)
                    .endUserIp(endUserIp);
            pickedQuery.forEach(options::query);
            try {
                return api.request(route.method(), filled, payload, options.build());
            } catch (LunixiApiException error) {
                boolean expired = error.statusCode() == 401
                        && error.code().map(CustomerSessionErrorCode.CUSTOMER_SESSION_INVALID::equals).orElse(false);
                if (expired && attempt == 0) {
                    token = tokens.refresh(customerKey, store, token).accessToken();
                    continue;
                }
                LunixiApiException typed = WalletCustomerSessionErrors.typed(error, customerKey, expired);
                if (typed instanceof WalletCustomerSessionException session && session.sessionEnded()) {
                    store.delete(customerKey);
                }
                throw typed;
            }
        }
    }
}
