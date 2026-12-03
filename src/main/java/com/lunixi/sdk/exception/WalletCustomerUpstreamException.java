package com.lunixi.sdk.exception;

import java.util.Map;

/**
 * {@code 502 AUTH_UPSTREAM_ERROR} on a customer session route: a service error. The auth service answered with a
 * code outside the contract; the gateway returns no detail. The SDK does not retry it ({@link #retryable()} is
 * {@code false}) and the session is not ended (through the portal the stored tokens are kept). Do not change the
 * request; the same call may succeed a little later.
 */
public class WalletCustomerUpstreamException extends WalletCustomerSessionException {

    private static final long serialVersionUID = 1L;

    /** The machine-readable error code. */
    public static final String CODE = "AUTH_UPSTREAM_ERROR";

    /** @return {@code false}: the SDK never retries this error by itself */
    public boolean retryable() {
        return false;
    }

    public WalletCustomerUpstreamException(String message, int statusCode, String code, Map<String, Object> response, String requestId,
            boolean sessionEnded, String customerKey) {
        super(message, statusCode, code, response, requestId, sessionEnded, customerKey);
    }
}
