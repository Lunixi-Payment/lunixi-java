package com.lunixi.sdk.exception;

import java.util.Map;

/**
 * {@code 401 AUTH_SESSION_BINDING_MISMATCH} (the request was signed by another key or tenant than the one that
 * opened the session) or {@code AUTH_SESSION_BINDING_REQUIRED}. The session is not burned
 * ({@link #sessionEnded()} is {@code false}); the request was made with the wrong key.
 */
public class WalletCustomerSessionBindingException extends WalletCustomerSessionException {

    private static final long serialVersionUID = 1L;

    public WalletCustomerSessionBindingException(String message, int statusCode, String code, Map<String, Object> response, String requestId,
            boolean sessionEnded, String customerKey) {
        super(message, statusCode, code, response, requestId, sessionEnded, customerKey);
    }
}
