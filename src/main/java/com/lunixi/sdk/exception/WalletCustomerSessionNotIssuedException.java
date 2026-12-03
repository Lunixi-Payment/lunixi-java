package com.lunixi.sdk.exception;

import java.time.Duration;
import java.util.Map;

/**
 * {@code 503 WALLET_CUSTOMER_SESSION_NOT_ISSUED}: the code was accepted and consumed but no session was opened. Do
 * not retry the completion; start a new session.
 */
public class WalletCustomerSessionNotIssuedException extends ServiceUnavailableException {

    private static final long serialVersionUID = 1L;

    /** The machine-readable error code. */
    public static final String CODE = "WALLET_CUSTOMER_SESSION_NOT_ISSUED";

    public WalletCustomerSessionNotIssuedException(String message, int statusCode, Map<String, Object> response, String requestId,
            Duration retryAfter) {
        super(message, statusCode, CODE, response, requestId, retryAfter);
    }
}
