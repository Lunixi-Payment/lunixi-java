package com.lunixi.sdk.wallet;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * Where the customer session records of {@code client.wallet().portal(...)} live, one per customer key. Encrypt the
 * records at rest: each portal call and each refresh also carries the signature of the key that opened the session, so
 * a leaked token alone does not open the wallet, but keep them encrypted all the same.
 *
 * <p>Refresh is single-flight per customer key inside one JVM ({@link com.lunixi.sdk.LunixiClient}). Override
 * {@link #withLock} when several processes or servers share the store: a refresh token sent twice revokes the whole
 * session ({@code 401 AUTH_REFRESH_REUSED}). {@link InMemoryWalletCustomerTokenStore} is for tests and single-process
 * servers. Implementations must be safe for concurrent use.
 */
public interface WalletCustomerTokenStore {

    /**
     * @param customerKey the customer key
     * @return the stored record, or empty
     */
    Optional<WalletCustomerSessionRecord> get(String customerKey);

    /**
     * Stores the record of the customer, replacing the previous one.
     *
     * @param customerKey the customer key
     * @param record      the record
     */
    void set(String customerKey, WalletCustomerSessionRecord record);

    /**
     * Drops the record of the customer.
     *
     * @param customerKey the customer key
     */
    void delete(String customerKey);

    /**
     * Runs {@code work} while holding a lock on the customer that other processes sharing the store respect. The
     * default runs it without a cross-process lock (one process).
     *
     * @param customerKey the customer key
     * @param work        the refresh to run
     * @param <T>         the result type
     * @return {@code work}'s result
     */
    default <T> T withLock(String customerKey, Supplier<T> work) {
        return work.get();
    }
}
