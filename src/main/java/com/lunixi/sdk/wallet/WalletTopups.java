package com.lunixi.sdk.wallet;

import java.util.Map;

import com.lunixi.sdk.http.Envelope;

/** Card and agent top-ups ({@code client.wallet().topups()}). */
public final class WalletTopups {

    private final WalletInvoker invoker;

    WalletTopups(WalletInvoker invoker) {
        this.invoker = invoker;
    }

    /**
     * Starts a card top-up ({@code POST /wallet/topups/card}). Render {@code checkoutFormContent} (or follow
     * {@code redirectUrl} / {@code threeDsHtml}); the wallet is credited when the payment completes
     * ({@code wallet.topup.completed}).
     *
     * @param request        {@code creditWalletAccountId}, {@code amount}, {@code currency}; optional
     *                       {@code fundingMerchantId}, the saved-card tokens, {@code returnUrl} and
     *                       {@code paymentMethods} ({@link WalletValues.TopupFormMethod}, at most 16: narrows the
     *                       program's top-up form setting only; a method it does not offer is a 400),
     *                       {@code fundingCardId} (a saved funding card of the credited account's owner; not with the
     *                       saved-card tokens: 400; the key also needs {@code wallet:enduser:manage}: 403; an unknown
     *                       or removed card: 404 {@code WALLET_NOT_FOUND}) and {@code endUserId} (the owner; another
     *                       end user is a 400) and {@code force3D} (only true: forces 3-D Secure; false is a 400)
     * @param idempotencyKey required
     * @return the top-up ({@code data}). A new card always goes through 3-D Secure; a saved funding card may be 2D
     *     when the POS limits allow it. On the form path the answer also carries {@code checkoutToken} (the form
     *     session), {@code checkoutTokenExpiresAt} (ISO-8601; start a new top-up after it), {@code threeDsRequired}
     *     (true: send the card to {@code payments/form/3d}, false: {@code payments/form/2d}) and
     *     {@code cvcRequired} (ask for the CVC unless it is false)
     */
    public Map<String, Object> startCard(Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(invoker.call("startCardTopup", Map.of(), null, request, idempotencyKey));
    }

    /**
     * A refused top-up carries the bank's reason as {@code operation.declineCode} (a normalized key such as
     * {@code INSUFFICIENT_FUNDS}; null otherwise); {@code failureCode} stays as it was.
     *
     * @param operationId the top-up operation id
     * @return {@code {operation, history}} ({@code GET /wallet/topups/{operationId}})
     */
    public Map<String, Object> get(String operationId) {
        return Envelope.data(invoker.call("getTopup", WalletInvoker.path("operationId", operationId)));
    }

    /**
     * Refunds a card top-up to the card ({@code POST /wallet/topups/{operationId}/refund}). Four eyes:
     * {@code approverPrincipal} is required and must differ from {@code requesterPrincipal}; binding them to two real
     * people is your approval flow's job.
     *
     * @param operationId the top-up operation id
     * @param request     {@code reason}, {@code requesterPrincipal}, {@code approverPrincipal}
     * @return the refund ({@code data})
     */
    public Map<String, Object> refund(String operationId, Map<String, ?> request) {
        return Envelope.data(invoker.call("refundTopup", WalletInvoker.path("operationId", operationId), null,
                request, null));
    }

    /**
     * Cash top-up through an agent of the program ({@code POST /wallet/agent-topups}).
     *
     * @param request        {@code agentId}, {@code creditWalletAccountId}, {@code amount}, {@code currency}
     * @param idempotencyKey required
     * @return the top-up ({@code data})
     */
    public Map<String, Object> agent(Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(invoker.call("agentTopup", Map.of(), null, request, idempotencyKey));
    }

    /**
     * The top-up methods of a program ({@code GET /wallet/programs/{programId}/topup-methods}).
     *
     * @param programId the wallet program id
     * @return {@code topupMethods} (the methods {@link #startMethod} opens: {@code OPEN_BANKING},
     *     {@code REQUEST_TO_PAY}, {@code SHOPPING_LOAN}; empty when none) and {@code topupFormMethods} (the methods
     *     the card top-up form opens, {@link WalletValues.TopupFormMethod}; {@code ["CARD"]} without a setting)
     */
    public Map<String, Object> getMethods(String programId) {
        return Envelope.data(invoker.call("getProgramTopupMethods", WalletInvoker.path("programId", programId)));
    }

    /**
     * Banks the customer can choose for a method top-up ({@code GET /wallet/topups/method/banks}); empty when the
     * program does not offer the method.
     *
     * @param filters {@code programId}, {@code method} (both required)
     * @return {@code items} ({@code bankCode}, {@code bankName})
     */
    public Map<String, Object> listMethodBanks(Map<String, ?> filters) {
        return Envelope.data(invoker.call("listMethodTopupBanks", Map.of(), filters, null, null));
    }

    /**
     * Starts a top-up by open banking, request-to-pay or shopping loan (method)
     * ({@code POST /wallet/topups/method}).
     *
     * @param request {@code method}, {@code creditWalletAccountId}, {@code amount}, {@code currency}; optional
     *     {@code returnUrl}, {@code bankCode}, {@code iban}, {@code accountHolderName}, {@code buyer},
     *     {@code billingAddress}, {@code shippingAddress}
     * @param idempotencyKey required
     * @return the answer ({@code data})
     */
    public Map<String, Object> startMethod(Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(invoker.call("startMethodTopup", Map.of(), null, request, idempotencyKey));
    }

    /**
     * Shopping-loan top-up: starts the customer's verification (a code is sent)
     * ({@code POST /wallet/topups/:operationId/loan/verification}).
     *
     * @param operationId the operation id
     * @param request {@code identityNumber}, {@code birthDate}, {@code phone}
     * @return the answer ({@code data})
     */
    public Map<String, Object> startLoanVerification(String operationId, Map<String, ?> request) {
        return Envelope.data(invoker.call("startLoanTopupVerification",
                WalletInvoker.path("operationId", operationId), null, request, null));
    }

    /**
     * Shopping-loan top-up: sends the started verification's code again, no body
     * ({@code POST /wallet/topups/:operationId/loan/verification/resend}). Within 60 seconds 429
     * {@code WALLET_OTP_COOLDOWN} ({@code details.retryAfterSeconds}); after five codes 429
     * {@code WALLET_OTP_RESEND_LIMIT}.
     *
     * @param operationId the operation id
     * @return {@code verificationId}, {@code maskedPhone}, {@code expiresAt}, {@code resendAvailableAt}
     */
    public Map<String, Object> resendLoanVerification(String operationId) {
        return Envelope.data(invoker.call("resendLoanTopupVerification",
                WalletInvoker.path("operationId", operationId)));
    }

    /**
     * Shopping-loan top-up: the loan offers after the code ({@code POST /wallet/topups/:operationId/loan/offers}).
     *
     * @param operationId the operation id
     * @param request {@code verificationId}, {@code code}
     * @return the answer ({@code data})
     */
    public Map<String, Object> getLoanOffers(String operationId, Map<String, ?> request) {
        return Envelope.data(invoker.call("getLoanTopupOffers",
                WalletInvoker.path("operationId", operationId), null, request, null));
    }

    /**
     * Shopping-loan top-up: starts the chosen offer ({@code POST /wallet/topups/:operationId/loan/start}). Errors
     * of the loan steps: {@link WalletValues.LoanTopupErrorCode}.
     *
     * @param operationId the operation id
     * @param request {@code offerId}; optional {@code consent} ({@code textId}, {@code version}, {@code acceptedAt}
     *     ISO-8601 with a time zone: the consent text the customer accepted)
     * @param idempotencyKey required
     * @return the answer ({@code data})
     */
    public Map<String, Object> startLoan(String operationId, Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(invoker.call("startLoanTopupOffer",
                WalletInvoker.path("operationId", operationId), null, request, idempotencyKey));
    }
}
