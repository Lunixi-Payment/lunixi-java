package com.lunixi.sdk.bankconnect;

import java.util.List;

/**
 * POS account webhook event types (product {@code BANK_CONNECT}, subscription {@code bank_pos.*}), delivered in the
 * same signed envelope as every Lunixi webhook: verify with {@link com.lunixi.sdk.webhook.WebhookVerifier}, then read
 * with {@link BankPosDayClosed#fromEvent}.
 */
public final class BankPosEvents {

    /**
     * A POS account's day closed: the bank's end of day was read for the first time. Once per account and day,
     * usually after 01:30 the next day.
     */
    public static final String DAY_CLOSED = "bank_pos.day_closed";
    /** Subscription pattern covering every POS account event. */
    public static final String PATTERN = "bank_pos.*";
    /** Every event type known to this release. */
    public static final List<String> ALL = List.of(DAY_CLOSED);

    private BankPosEvents() {
    }
}
