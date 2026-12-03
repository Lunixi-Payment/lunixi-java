package com.lunixi.sdk.exception;

import java.util.Map;

/**
 * Wallet customer session (merchant-vouched, {@code /api/v1/wallet/customer-sessions} and the portal calls made with
 * its tokens). {@link #sessionEnded()} is {@code true} when the session can no longer be used and the customer has to
 * start a new one ({@code customerSessions().start}); through {@code wallet().portal(...)} the stored tokens of
 * {@link #customerKey()} are already deleted then.
 */
public class WalletCustomerSessionException extends LunixiApiException {

    private static final long serialVersionUID = 1L;

    private final boolean sessionEnded;
    private final String customerKey;

    public WalletCustomerSessionException(String message, int statusCode, String code, Map<String, Object> response,
                                          String requestId, boolean sessionEnded, String customerKey) {
        super(message, statusCode, code, response, requestId);
        this.sessionEnded = sessionEnded;
        this.customerKey = customerKey;
    }

    /** @return {@code true} when the session cannot be used any more (start a new one) */
    public boolean sessionEnded() {
        return sessionEnded;
    }

    /** @return the portal's customer key, or {@code null} when the error did not come through a portal client */
    public String customerKey() {
        return customerKey;
    }
}
