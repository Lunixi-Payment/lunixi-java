package com.lunixi.sdk.wallet;

import java.util.LinkedHashMap;
import java.util.Map;

import com.lunixi.sdk.exception.LunixiApiException;
import com.lunixi.sdk.http.Envelope;

/**
 * Merchant-vouched customer session ({@code client.wallet().customerSessions()},
 * {@code /api/v1/wallet/customer-sessions}). The end user must have been created with {@code customerContact} (else
 * 409 {@code WALLET_CUSTOMER_NOT_ENROLLED}). The code goes to that pinned contact over the channel the platform picks;
 * your signature replaces the password on first activation, never the code. The key needs
 * {@code wallet:customer-session:create} and {@code wallet:enduser:read}; a missing one is always 403
 * {@code auth.permission.forbidden} (body {@code required}, {@code missing}).
 *
 * <ol>
 *   <li>{@link #start} sends the code and returns {@code {challengeId, destinationMasked, deliveryChannel, expiresAt,
 *       codeLength, resendAvailableAt, passwordSetupRequired, otpPurpose}}. An ACTIVE customer sends
 *       {@code password} (signing in again, or an enrollment answered {@code LINKED_EXISTING}).</li>
 *   <li>{@link #complete} with the code (and {@code newPassword} when {@code passwordSetupRequired}) returns the
 *       tokens. Store them with {@code client.wallet().portal(customerKey, tokenStore).saveSession(result)}.</li>
 *   <li>{@link #refresh} rotates them; the portal does it for you, one at a time per customer (a reused refresh
 *       token revokes the session).</li>
 *   <li>{@link #revoke} ends this installation's access (user deleted, wallet detached, credentials changed) — not
 *       on logout.</li>
 * </ol>
 *
 * <p>{@code endUserIp} is sent as {@code X-Lunixi-End-User-Ip} (a signal only). Every call is sent once: no automatic
 * retry and no re-send after a {@code 401} (a verdict on the request: wrong password, binding). A {@code 502
 * AUTH_UPSTREAM_ERROR} ({@link com.lunixi.sdk.exception.WalletCustomerUpstreamException}) is a service error the SDK
 * does not retry; repeat the same call yourself later ({@code start} / {@code resend} with the same key).
 */
public final class WalletCustomerSessions {

    private final WalletInvoker invoker;

    WalletCustomerSessions(WalletInvoker invoker) {
        this.invoker = invoker;
    }

    /** Same as {@link #start(Map, String, String)} without an end-user IP. */
    public Map<String, Object> start(Map<String, ?> request, String idempotencyKey) {
        return start(request, idempotencyKey, null);
    }

    /**
     * Sends the code to the pinned contact ({@code POST /wallet/customer-sessions}).
     *
     * @param request        {@code programId}, {@code externalCustomerId}, {@code clientInstanceId},
     *                       {@code clientLabel}, {@code locale}; optional {@code password}
     * @param idempotencyKey required; reuse it when retrying
     * @param endUserIp      the customer's IP (IPv4 / IPv6), or {@code null}
     * @return the challenge ({@code data})
     */
    public Map<String, Object> start(Map<String, ?> request, String idempotencyKey, String endUserIp) {
        return Envelope.data(send("startCustomerSession", null, request, idempotencyKey, endUserIp));
    }

    /** Same as {@link #resend(Map, String, String)} without a key or an end-user IP. */
    public Map<String, Object> resend(Map<String, ?> request) {
        return resend(request, null, null);
    }

    /**
     * Sends the same challenge's code again ({@code resendAvailableAt} tells when).
     *
     * @param request        {@code programId}, {@code externalCustomerId}, {@code clientInstanceId},
     *                       {@code challengeId}; optional {@code locale}
     * @param idempotencyKey optional; sent only when given
     * @param endUserIp      the customer's IP, or {@code null}
     * @return the challenge ({@code data})
     */
    public Map<String, Object> resend(Map<String, ?> request, String idempotencyKey, String endUserIp) {
        return Envelope.data(send("resendCustomerSession", null, request, idempotencyKey, endUserIp));
    }

    /** Same as {@link #complete(Map, String, String)} without a key or an end-user IP. */
    public Map<String, Object> complete(Map<String, ?> request) {
        return complete(request, null, null);
    }

    /**
     * Consumes the code. Sent once, never retried: the code is consumed on the first answer. 503
     * {@code WALLET_CUSTOMER_SESSION_NOT_ISSUED}
     * ({@link com.lunixi.sdk.exception.WalletCustomerSessionNotIssuedException}) = no session was opened; start again.
     *
     * @param request        {@code programId}, {@code externalCustomerId}, {@code clientInstanceId},
     *                       {@code challengeId}, {@code code} (4–10 digits, a string); optional {@code newPassword}
     *                       (8–256, on first activation), {@code locale}
     * @param idempotencyKey optional; sent only when given
     * @param endUserIp      the customer's IP, or {@code null}
     * @return the tokens ({@code data}): store them with {@link WalletPortalClient#saveSession}
     */
    public Map<String, Object> complete(Map<String, ?> request, String idempotencyKey, String endUserIp) {
        return Envelope.data(send("completeCustomerSession", null, request, idempotencyKey, endUserIp));
    }

    /** Same as {@link #refresh(String, String)} without an end-user IP. */
    public Map<String, Object> refresh(String refreshToken) {
        return refresh(refreshToken, null);
    }

    /**
     * Rotates the tokens; signed with the key that opened the session. Sent once: re-sending a refresh token the
     * gateway already rotated revokes the session
     * ({@link com.lunixi.sdk.exception.WalletCustomerRefreshReusedException}). Prefer the portal client, which
     * serialises refreshes per customer. The route takes no {@code Idempotency-Key}.
     *
     * @param refreshToken the refresh token ({@code at_custr_…})
     * @param endUserIp    the customer's IP, or {@code null}
     * @return the new tokens ({@code data})
     */
    public Map<String, Object> refresh(String refreshToken, String endUserIp) {
        return Envelope.data(send("refreshCustomerSession", null, body(refreshToken), null, endUserIp));
    }

    /** Same as {@link #revoke(Map, String)} without an end-user IP. */
    public Map<String, Object> revoke(Map<String, ?> target) {
        return revoke(target, null);
    }

    /**
     * {@code {revoked: true}} ({@code DELETE /wallet/customer-sessions}, the target in the signed query, no body).
     * Only this installation's device and its sessions are revoked; the wallet link stays. Idempotent: 503
     * {@code WALLET_CUSTOMER_REVOKE_INCOMPLETE} ({@link com.lunixi.sdk.exception.WalletCustomerRevokeIncompleteException})
     * = send the same call again.
     *
     * @param target    {@code programId}, {@code externalCustomerId}, {@code clientInstanceId}; optional
     *                  {@code reason} ({@link WalletValues.CustomerSessionRevokeReason}, default
     *                  {@code WALLET_DETACHED})
     * @param endUserIp the customer's IP, or {@code null}
     * @return the answer ({@code data})
     */
    public Map<String, Object> revoke(Map<String, ?> target, String endUserIp) {
        return Envelope.data(send("revokeCustomerSession", target == null ? Map.of() : target, null, null,
                endUserIp));
    }

    /** The refresh call for the token refresher: the gateway's untyped error, sent once. */
    Map<String, Object> refreshUntyped(String refreshToken) {
        Map<String, Object> envelope = invoker.call("refreshCustomerSession", Map.of(), null, body(refreshToken), null,
                new WalletInvoker.Extra(null, true, false));
        return Envelope.data(envelope);
    }

    private Map<String, Object> send(String routeName, Map<String, ?> query, Map<String, ?> body,
                                     String idempotencyKey, String endUserIp) {
        try {
            return invoker.call(routeName, Map.of(), query, body, idempotencyKey,
                    new WalletInvoker.Extra(endUserIp, true, false));
        } catch (LunixiApiException error) {
            throw WalletCustomerSessionErrors.typed(error, null, false);
        }
    }

    private static Map<String, Object> body(String refreshToken) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("refreshToken", refreshToken);
        return body;
    }
}
