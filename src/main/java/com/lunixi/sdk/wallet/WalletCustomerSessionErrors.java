package com.lunixi.sdk.wallet;

import java.util.Set;

import com.lunixi.sdk.exception.LunixiApiException;
import com.lunixi.sdk.exception.ServiceUnavailableException;
import com.lunixi.sdk.exception.WalletCustomerRefreshReusedException;
import com.lunixi.sdk.exception.WalletCustomerRevokeIncompleteException;
import com.lunixi.sdk.exception.WalletCustomerSessionBindingException;
import com.lunixi.sdk.exception.WalletCustomerSessionException;
import com.lunixi.sdk.exception.WalletCustomerSessionExpiredException;
import com.lunixi.sdk.exception.WalletCustomerSessionNotIssuedException;
import com.lunixi.sdk.exception.WalletCustomerUpstreamException;
import com.lunixi.sdk.wallet.WalletValues.CustomerSessionErrorCode;

/** Maps a gateway error of a customer session route or portal call to the typed session exception. */
final class WalletCustomerSessionErrors {

    /** Codes after which the session cannot be used any more (start a new one). */
    private static final Set<String> SESSION_ENDED = Set.of(
            CustomerSessionErrorCode.SESSION_EXPIRED,
            CustomerSessionErrorCode.REFRESH_INVALID,
            CustomerSessionErrorCode.CUSTOMER_REAUTH_REQUIRED,
            CustomerSessionErrorCode.DEVICE_REVERIFY_REQUIRED);
    private static final Set<String> BINDING = Set.of(
            CustomerSessionErrorCode.SESSION_BINDING_MISMATCH,
            CustomerSessionErrorCode.SESSION_BINDING_REQUIRED);

    private WalletCustomerSessionErrors() {
    }

    /**
     * @param error        the gateway error
     * @param customerKey  the portal's customer key, or {@code null}
     * @param sessionEnded {@code true} to type an otherwise untyped error as an ended session
     * @return the typed exception, or {@code error} itself when no typed form applies
     */
    static LunixiApiException typed(LunixiApiException error, String customerKey, boolean sessionEnded) {
        if (error instanceof WalletCustomerSessionException || error instanceof WalletCustomerSessionNotIssuedException
                || error instanceof WalletCustomerRevokeIncompleteException) {
            return error;
        }
        String code = error.code().orElse(null);
        String message = error.getMessage();
        int status = error.statusCode();
        String requestId = error.requestId().orElse(null);
        LunixiApiException typed;
        if (CustomerSessionErrorCode.SESSION_NOT_ISSUED.equals(code)) {
            typed = new WalletCustomerSessionNotIssuedException(message, status, error.response(), requestId,
                    retryAfter(error));
        } else if (CustomerSessionErrorCode.REVOKE_INCOMPLETE.equals(code)) {
            typed = new WalletCustomerRevokeIncompleteException(message, status, error.response(), requestId,
                    retryAfter(error));
        } else if (CustomerSessionErrorCode.UPSTREAM_ERROR.equals(code)) {
            typed = new WalletCustomerUpstreamException(message, status, code, error.response(), requestId, false,
                    customerKey);
        } else if (code != null && BINDING.contains(code)) {
            typed = new WalletCustomerSessionBindingException(message, status, code, error.response(), requestId,
                    false, customerKey);
        } else if (CustomerSessionErrorCode.REFRESH_REUSED.equals(code)) {
            typed = new WalletCustomerRefreshReusedException(message, status, code, error.response(), requestId,
                    true, customerKey);
        } else if ((code != null && SESSION_ENDED.contains(code)) || sessionEnded) {
            typed = new WalletCustomerSessionExpiredException(message, status, code, error.response(), requestId,
                    true, customerKey);
        } else {
            return error;
        }
        typed.initCause(error);
        return typed;
    }

    /** No session stored, or its refresh token expired: start a new session ({@code statusCode} 0). */
    static WalletCustomerSessionExpiredException missing(String customerKey, String message) {
        return new WalletCustomerSessionExpiredException(message, 0, null, null, null, true, customerKey);
    }

    private static java.time.Duration retryAfter(LunixiApiException error) {
        return error instanceof ServiceUnavailableException unavailable ? unavailable.retryAfter().orElse(null) : null;
    }
}
