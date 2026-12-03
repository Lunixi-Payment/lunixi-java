package com.lunixi.sdk.exception;

import java.util.Map;

/**
 * {@code 401 AUTH_REFRESH_REUSED}: a refresh token that was already rotated was sent again. The gateway has revoked
 * the whole session; start a new one.
 */
public class WalletCustomerRefreshReusedException extends WalletCustomerSessionException {

    private static final long serialVersionUID = 1L;

    public WalletCustomerRefreshReusedException(String message, int statusCode, String code, Map<String, Object> response, String requestId,
            boolean sessionEnded, String customerKey) {
        super(message, statusCode, code, response, requestId, sessionEnded, customerKey);
    }
}
