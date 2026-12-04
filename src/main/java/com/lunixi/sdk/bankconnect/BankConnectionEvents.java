package com.lunixi.sdk.bankconnect;

import java.util.List;

/**
 * Bank connection webhook event types (product {@code BANK_CONNECT}, subscription {@code bank_connection.*}),
 * delivered in the same signed envelope as every Lunixi webhook: verify with
 * {@link com.lunixi.sdk.webhook.WebhookVerifier}, then read with {@link BankConnectionProviderChanged#fromEvent}.
 */
public final class BankConnectionEvents {

    /**
     * A connection was moved to another provider of the same bank. The previous connection becomes
     * {@code DISCONNECTED} ({@link BankConnectValues.ConnectionStatusReason#PROVIDER_MIGRATED}), a new connection takes
     * its place, and {@code accountLinks} maps each previous account id to the new one. Once per move; the event id is
     * the same on every redelivery: dedupe on it.
     */
    public static final String PROVIDER_CHANGED = "bank_connection.provider_changed";
    /** Subscription pattern covering every bank connection event. */
    public static final String PATTERN = "bank_connection.*";
    /** Every event type known to this release. */
    public static final List<String> ALL = List.of(PROVIDER_CHANGED);

    private BankConnectionEvents() {
    }
}
