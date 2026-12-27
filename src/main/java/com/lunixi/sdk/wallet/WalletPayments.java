package com.lunixi.sdk.wallet;

import java.util.Map;

import com.lunixi.sdk.http.Envelope;

/**
 * The end user pays the merchant ({@code client.wallet().payments()}). The creditor is the wallet terminal bound to
 * the signing key ({@code WALLET_TERMINAL_*} 403 without one); a {@code businessAccountId} in the body is refused.
 */
public final class WalletPayments {

    private final WalletInvoker invoker;

    WalletPayments(WalletInvoker invoker) {
        this.invoker = invoker;
    }

    /**
     * Asks the buyer (by wallet number or phone) to pay ({@code POST /wallet/payments/buy}); approve with
     * {@link #approve}.
     *
     * @param request        {@code amount}, {@code currency}, {@code paymentPurpose}, {@code basketItems} (1-200 items,
     *                       {@link WalletValues.BasketItemFields}; the prices add up to {@code amount}); optional
     *                       {@code buyerWalletNo}, {@code buyerPhone}, {@code orderRef}, {@code cashierRef},
     *                       {@code otpDestination}, {@code otpChannel}, {@code locale}, {@code orderDescription},
     *                       {@code couponCode}, {@code pointsToUse} (positive integer string): a coupon and loyalty
     *                       points applied at payment; the answer adds {@code discountTotal}, {@code customerCharge}
     *                       (taken from the buyer's balance) and {@code discounts}; {@code priceQuoteId} (the
     *                       {@code quoteId} of {@link #priceBasket}: same customer, terminal, basket and amount; the
     *                       instant discount is taken off what the customer pays)
     * @param idempotencyKey required
     * @return the payment ({@code data})
     */
    public Map<String, Object> request(Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(invoker.call("requestPayment", Map.of(), null, request, idempotencyKey));
    }

    /**
     * Platform payment ({@code POST /wallet/payments/platform/buy}, key permission {@code wallet:payment:platform}):
     * asks the buyer to pay any business wallet of the program, named by the business's own customer id. Same answer
     * as {@link #request}; approve with {@link #approve}. With this permission {@link #refund} works only on payments
     * started here.
     *
     * @param request        {@code amount}, {@code currency}, {@code paymentPurpose}, {@code basketItems},
     *                       {@code businessExternalCustomerId} (1-128, a business wallet in the buyer's program);
     *                       optional {@code buyerExternalCustomerId}, {@code buyerWalletNo}, {@code buyerPhone},
     *                       {@code orderRef}, {@code otpDestination}, {@code otpChannel}, {@code locale},
     *                       {@code orderDescription}, {@code couponCode}, {@code pointsToUse}, {@code priceQuoteId}
     *                       (no {@code cashierRef})
     * @param idempotencyKey required
     * @return the payment ({@code data})
     */
    public Map<String, Object> platformBuy(Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(invoker.call("requestPlatformPayment", Map.of(), null, request, idempotencyKey));
    }

    /**
     * Coupon / points preview at payment ({@code POST /wallet/payments/quote}): coupon discount, points used and
     * their value, remaining amount and the most points usable. Reserves nothing; fees and tax are not part of it.
     *
     * @param request {@code amount}, {@code currency}; optional {@code buyerWalletNo}, {@code buyerPhone},
     *                {@code couponCode}, {@code pointsToUse} (omit it to read only {@code maxUsablePoints})
     * @return the preview ({@code data})
     */
    public Map<String, Object> quote(Map<String, ?> request) {
        return Envelope.data(invoker.call("quotePaymentDiscount", Map.of(), null, request, null));
    }

    /**
     * Instant discount at the till before the payment ({@code POST /wallet/baskets/price}; no
     * {@code Idempotency-Key}): prices the basket with the INSTANT campaigns
     * ({@link WalletValues.CampaignApplyMode#INSTANT}). The basket follows the payment rules (required, the prices add
     * up to {@code amount}, at most 200 items, {@code orderDescription} only with a basket); a
     * {@code businessAccountId} is refused. A payment code is only read, not used up. Send the answer's
     * {@code quoteId} (valid 2 minutes, single use; null when no campaign applies) to {@link #request},
     * {@link #platformBuy} or {@link #collect} as {@code priceQuoteId}; errors are
     * {@link WalletValues.PriceQuoteErrorCode}.
     *
     * @param request {@code amount}, {@code currency}, {@code basketItems}; optional {@code buyerWalletNo},
     *                {@code buyerPhone}, {@code paymentCode}, {@code orderDescription}
     * @return {@code quoteId}, {@code currency}, {@code amount}, {@code discountTotal}, {@code payableAmount},
     *         {@code expiresAt}, {@code discounts} ({@code [{campaignId, amount, lines: [{lineNo, amount}]}]})
     *         ({@code data})
     */
    public Map<String, Object> priceBasket(Map<String, ?> request) {
        return Envelope.data(invoker.call("priceBasket", Map.of(), null, request, null));
    }

    /**
     * Approves a requested payment for the buyer ({@code POST /wallet/payments/{operationId}/approve}).
     *
     * @param operationId    the payment operation id
     * @param request        {@code buyerEndUserId}, {@code integrityHash}, {@code nonce}; optional {@code otpCode},
     *                       {@code trustedActionToken}
     * @param idempotencyKey required
     * @return the payment ({@code data})
     */
    public Map<String, Object> approve(String operationId, Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(invoker.call("approvePayment", WalletInvoker.path("operationId", operationId), null,
                request, idempotencyKey));
    }

    /**
     * Collects with the payment code the buyer shows ({@code POST /wallet/collect}).
     *
     * @param request        {@code code}, {@code amount}, {@code currency}, {@code basketItems}; optional
     *                       {@code orderRef}, {@code paymentPurpose}, {@code locale}, {@code orderDescription},
     *                       {@code couponCode}. Points are chosen by the customer when creating the code
     *                       ({@code pointsToUse} here is refused, 400 {@code WALLET_POINTS_NOT_ACCEPTED}); the
     *                       answer carries {@code discountTotal}, {@code customerCharge} and {@code discounts};
     *                       {@code priceQuoteId} from {@link #priceBasket}
     * @param idempotencyKey required
     * @return the payment ({@code data})
     */
    public Map<String, Object> collect(Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(invoker.call("collectByCode", Map.of(), null, request, idempotencyKey));
    }

    /**
     * @return {@code {operation, history}} ({@code GET /wallet/payments/{operationId}}); {@code operation} carries the
     *         basket ({@link WalletValues.BasketItemFields#DETAIL_FIELDS})
     */
    public Map<String, Object> get(String operationId) {
        return Envelope.data(invoker.call("getPayment", WalletInvoker.path("operationId", operationId)));
    }

    /**
     * Refunds a completed payment in full or in part ({@code POST /wallet/payments/{operationId}/refund}); the
     * payment becomes {@code REVERSED} with the last refund.
     *
     * @param operationId    the payment
     * @param request        optional {@code amount} (without it and {@code items}: the remaining amount),
     *                       {@code items} ({@code lineNo}, {@code amount?}, {@code quantity?}: the returned basket
     *                       lines), {@code reason}; checks {@code currency}, {@code orderRef}; may be empty
     * @param idempotencyKey required; the refund's identity: retry a timeout or 5xx with the same key; a new key is
     *                       a new refund
     * @return the refund ({@code data}): {@code refundedAmount} is the refund's principal (discount included);
     *         {@code customerRefundAmount} is what goes back to the customer ({@code customerCashAmount} to the main
     *         balance + {@code customerRewardAmount} to the reward balance), {@code discountRefundAmount} the share
     *         returned to the discount's payer, {@code totalCustomerRefunded} the running total (minor-unit strings,
     *         null for an older refund that cannot be split)
     */
    public Map<String, Object> refund(String operationId, Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(invoker.call("refundPayment", WalletInvoker.path("operationId", operationId), null,
                request == null ? Map.of() : request, idempotencyKey));
    }

    /** @return the business account's commission ({@code GET /wallet/business-accounts/{id}/commission}) */
    public Map<String, Object> getCommission(String businessAccountId) {
        return Envelope.data(invoker.call("getBusinessCommission",
                WalletInvoker.path("businessAccountId", businessAccountId)));
    }
}
