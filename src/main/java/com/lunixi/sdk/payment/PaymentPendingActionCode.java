package com.lunixi.sdk.payment;

import java.util.List;

/**
 * Envelope {@code code} of {@code voidPayment} on a {@code PROCESSING} payment with an open request waiting for the
 * buyer (Request to Pay approval, bank transfer instruction, QR): the request is cancelled through the shared
 * cancellation and the answer's {@code code} (in the envelope {@code voidPayment} returns) is the result. Follow
 * the final result with {@code get} or the webhook.
 */
public final class PaymentPendingActionCode {

    /** The request was closed and no money moved; the payment is {@code FAILED}. */
    public static final String CANCELLED = "payment.pending_action.cancelled";
    /** The buyer paid during the cancellation; the payment is {@code CAPTURED}. */
    public static final String ALREADY_COMPLETED = "payment.pending_action.already_completed";
    /**
     * The provider does not withdraw the request now; it stays open (the buyer can reject it in their bank).
     */
    public static final String NOT_CANCELLABLE = "payment.pending_action.not_cancellable";
    /** The result is being verified; the payment is {@code NEEDS_RECONCILIATION}. */
    public static final String CANCEL_UNCONFIRMED = "payment.pending_action.cancel_unconfirmed";
    /** Nothing is open; try again in a few seconds. */
    public static final String NOT_OPEN = "payment.pending_action.not_open";
    /** The request is being processed; try again in a few seconds. */
    public static final String BUSY = "payment.pending_action.busy";

    /** Every code. */
    public static final List<String> ALL = List.of(CANCELLED, ALREADY_COMPLETED, NOT_CANCELLABLE, CANCEL_UNCONFIRMED,
            NOT_OPEN, BUSY);

    private PaymentPendingActionCode() {
    }
}
