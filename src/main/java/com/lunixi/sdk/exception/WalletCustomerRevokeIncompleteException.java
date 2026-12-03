package com.lunixi.sdk.exception;

import java.time.Duration;
import java.util.Map;

/**
 * {@code 503 WALLET_CUSTOMER_REVOKE_INCOMPLETE}: the revocation was recorded but closing the access did not finish.
 * Send the same {@code revoke} again (it is idempotent: an already revoked installation answers 200).
 */
public class WalletCustomerRevokeIncompleteException extends ServiceUnavailableException {

    private static final long serialVersionUID = 1L;

    /** The machine-readable error code. */
    public static final String CODE = "WALLET_CUSTOMER_REVOKE_INCOMPLETE";

    public WalletCustomerRevokeIncompleteException(String message, int statusCode, Map<String, Object> response, String requestId,
            Duration retryAfter) {
        super(message, statusCode, CODE, response, requestId, retryAfter);
    }
}
