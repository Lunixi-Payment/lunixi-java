package com.lunixi.sdk.wallet;

/**
 * The stored session of one customer (a {@link WalletCustomerTokenStore} record): the same fields as the other Lunixi
 * SDKs ({@code accessToken}, {@code refreshToken}, {@code sessionId}, {@code expiresAt}, {@code refreshExpiresAt}), so
 * one store can serve several of them. The tokens are secrets: encrypt the record at rest. {@link #toString()} never
 * prints them.
 *
 * @param accessToken      the customer access token ({@code at_cust_…})
 * @param refreshToken     the refresh token ({@code at_custr_…}); sent once per rotation
 * @param sessionId        the session id, or {@code null}
 * @param expiresAt        when the access token expires, epoch seconds
 * @param refreshExpiresAt when the refresh token expires, epoch seconds
 */
public record WalletCustomerSessionRecord(String accessToken, String refreshToken, String sessionId, long expiresAt,
                                          long refreshExpiresAt) {

    @Override
    public String toString() {
        return "WalletCustomerSessionRecord[sessionId=" + sessionId + ", expiresAt=" + expiresAt
                + ", refreshExpiresAt=" + refreshExpiresAt + "]";
    }
}
