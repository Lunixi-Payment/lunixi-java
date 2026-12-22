package com.lunixi.sdk.wallet;

import java.util.Map;

import com.lunixi.sdk.http.Envelope;

/**
 * Wallet-to-wallet transfers and transfers to an IBAN ({@code client.wallet().transfers()}).
 *
 * <p>Money moves in two steps: {@code initiate…} reserves the limit and returns {@code {operationId, integrityHash,
 * nonce, otpRequired, …}}; {@code complete…} with the same {@code integrityHash} and {@code nonce} (and the OTP when
 * {@code otpRequired}) commits it. The complete calls put {@code operationId} into the body themselves. Quote first
 * to show the fee; send its {@code feeQuoteToken} back to {@code initiate…} to hold that fee
 * ({@code scheduleVersionId} keeps working). If the fee changed before the customer confirmed, {@code initiate…} is
 * refused ({@link WalletValues.FeeErrorCode#isRequoteRequired}): quote again, show the new fee and ask again. Every
 * call names the end user it moves money for ({@code endUserId}).
 */
public final class WalletTransfers {

    private final WalletInvoker invoker;

    WalletTransfers(WalletInvoker invoker) {
        this.invoker = invoker;
    }

    /** Quotes a wallet-to-wallet transfer ({@code POST /wallet/transfers/w2w/quote}). */
    public Map<String, Object> quoteW2W(Map<String, ?> request) {
        return Envelope.data(invoker.call("quoteW2W", Map.of(), null, request, null));
    }

    /** Starts a wallet-to-wallet transfer ({@code POST /wallet/transfers/w2w}; {@code Idempotency-Key} required). */
    public Map<String, Object> initiateW2W(Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(invoker.call("initiateW2W", Map.of(), null, request, idempotencyKey));
    }

    /**
     * Commits a wallet-to-wallet transfer ({@code POST /wallet/transfers/w2w/{operationId}/complete}).
     *
     * @param operationId    the operation id from {@link #initiateW2W}
     * @param request        {@code endUserId}, {@code integrityHash}, {@code nonce}; optional {@code otpCode},
     *                       {@code trustedActionToken}
     * @param idempotencyKey required
     * @return the operation ({@code data})
     */
    public Map<String, Object> completeW2W(String operationId, Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(invoker.call("completeW2W", WalletInvoker.path("operationId", operationId), null,
                WalletInvoker.withOperationId(operationId, request), idempotencyKey));
    }

    /**
     * Sends the code of a wallet-to-wallet transfer again
     * ({@code POST /wallet/transfers/w2w/{operationId}/otp/resend}; no {@code Idempotency-Key}). Only for a transfer
     * started with the merchant API that is still waiting for the code; the channel and the destination stay as on
     * the first send. Refused before {@code resendAvailableAt} and after the most sends; the previous code stops
     * working.
     *
     * @param operationId the operation id from {@link #initiateW2W}
     * @param request     {@code endUserId}; optional {@code otpDestination} (the first send's), {@code locale}
     * @return {@code operationId}, {@code otpChannel}, {@code destinationMasked}, {@code expiresAt},
     *         {@code resendAvailableAt} ({@code data})
     */
    public Map<String, Object> resendW2WOtp(String operationId, Map<String, ?> request) {
        return Envelope.data(invoker.call("resendW2WOtp", WalletInvoker.path("operationId", operationId), null,
                request, null));
    }

    /**
     * Cancels a wallet-to-wallet transfer ({@code POST /wallet/transfers/w2w/{operationId}/cancel}; no
     * {@code Idempotency-Key}). Only for a transfer started with the merchant API that is not completed
     * ({@code INITIALIZED}, {@code CHALLENGED}); a completed or held one is refused
     * ({@code WALLET_OPERATION_STATE_INVALID}). The transfer becomes {@code FAILED} ({@code failureCode}
     * {@code WALLET_TRANSFER_CANCELLED}), the reserved limit is released and {@code wallet.transfer.failed} is sent;
     * no money moves. A repeat returns the same answer.
     *
     * @param operationId the operation id from {@link #initiateW2W}
     * @param request     {@code endUserId}
     * @return {@code operationId}, {@code status}, {@code failureCode} ({@code data})
     */
    public Map<String, Object> cancelW2W(String operationId, Map<String, ?> request) {
        return Envelope.data(invoker.call("cancelW2W", WalletInvoker.path("operationId", operationId), null,
                request, null));
    }

    /** Quotes a transfer to an IBAN ({@code POST /wallet/transfers/w2iban/quote}). */
    public Map<String, Object> quoteW2Iban(Map<String, ?> request) {
        return Envelope.data(invoker.call("quoteW2Iban", Map.of(), null, request, null));
    }

    /** Starts a transfer to an IBAN ({@code POST /wallet/transfers/w2iban}; {@code Idempotency-Key} required). */
    public Map<String, Object> initiateW2Iban(Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(invoker.call("initiateW2Iban", Map.of(), null, request, idempotencyKey));
    }

    /** Commits a transfer to an IBAN ({@code POST /wallet/transfers/w2iban/{operationId}/complete}). */
    public Map<String, Object> completeW2Iban(String operationId, Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(invoker.call("completeW2Iban", WalletInvoker.path("operationId", operationId), null,
                WalletInvoker.withOperationId(operationId, request), idempotencyKey));
    }
}
