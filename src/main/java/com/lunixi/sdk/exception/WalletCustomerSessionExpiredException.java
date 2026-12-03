package com.lunixi.sdk.exception;

import java.util.Map;

/**
 * The session can no longer be used: expired, revoked, refresh token invalid, re-authentication required, or no
 * session is stored for the customer ({@code statusCode} 0). Start a new session.
 */
public class WalletCustomerSessionExpiredException extends WalletCustomerSessionException {

    private static final long serialVersionUID = 1L;

    public WalletCustomerSessionExpiredException(String message, int statusCode, String code, Map<String, Object> response, String requestId,
            boolean sessionEnded, String customerKey) {
        super(message, statusCode, code, response, requestId, sessionEnded, customerKey);
    }
}
