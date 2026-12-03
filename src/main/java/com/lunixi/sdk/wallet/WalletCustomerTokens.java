package com.lunixi.sdk.wallet;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.LongConsumer;
import java.util.function.LongSupplier;

import com.lunixi.sdk.exception.ConfigurationException;
import com.lunixi.sdk.exception.LunixiApiException;
import com.lunixi.sdk.exception.LunixiException;
import com.lunixi.sdk.exception.WalletCustomerSessionException;
import com.lunixi.sdk.wallet.WalletValues.CustomerSessionErrorCode;

/**
 * Hands out a usable access token per customer and refreshes it, one refresh at a time per customer key: every portal
 * client of one {@link com.lunixi.sdk.LunixiClient} shares this object (and its in-JVM single flight). Inside the
 * flight the store's {@link WalletCustomerTokenStore#withLock} runs the refresh; under the lock the store is read
 * again, and a record that another caller already refreshed is used instead of refreshing.
 */
final class WalletCustomerTokens {

    /** How long to wait for another process's refresh, in milliseconds (gateway lock: 5 s). */
    static final List<Long> REFRESH_IN_PROGRESS_WAITS_MS = List.of(250L, 500L, 1000L, 1500L);

    private final Function<String, Map<String, Object>> refresher;
    private final LongConsumer sleeper;
    private final LongSupplier clock;
    private final Map<String, CompletableFuture<WalletCustomerSessionRecord>> inflight = new ConcurrentHashMap<>();

    /**
     * @param refresher the signed refresh call (refresh token → the answer's {@code data}), sent once; it throws
     *                  the gateway's untyped error so this class can type it with the customer key
     */
    WalletCustomerTokens(Function<String, Map<String, Object>> refresher) {
        this(refresher, WalletCustomerTokens::sleep, () -> System.currentTimeMillis() / 1000L);
    }

    /** With an injectable sleep (milliseconds) and clock (epoch seconds), for tests. */
    WalletCustomerTokens(Function<String, Map<String, Object>> refresher, LongConsumer sleeper, LongSupplier clock) {
        this.refresher = refresher;
        this.sleeper = sleeper;
        this.clock = clock;
    }

    /** The stored record; a missing session is a {@code WalletCustomerSessionExpiredException} ({@code statusCode} 0). */
    WalletCustomerSessionRecord read(String customerKey, WalletCustomerTokenStore store) {
        Optional<WalletCustomerSessionRecord> stored = store.get(customerKey);
        if (stored == null || stored.isEmpty()) {
            throw WalletCustomerSessionErrors.missing(customerKey,
                    "No customer session is stored for this customer; start a new session.");
        }
        WalletCustomerSessionRecord record = stored.get();
        if (record.accessToken() == null || record.refreshToken() == null) {
            throw new ConfigurationException("tokenStore.get() returned a record without accessToken and "
                    + "refreshToken.");
        }
        return record;
    }

    WalletCustomerSessionRecord save(String customerKey, WalletCustomerTokenStore store, Map<String, ?> issued) {
        WalletCustomerSessionRecord record = record(issued, null, clock.getAsLong());
        store.set(customerKey, record);
        return record;
    }

    /** An access token valid for at least {@code skewSeconds} more; refreshed first otherwise. */
    String accessToken(String customerKey, WalletCustomerTokenStore store, int skewSeconds) {
        WalletCustomerSessionRecord record = read(customerKey, store);
        if (record.expiresAt() - skewSeconds > clock.getAsLong()) {
            return record.accessToken();
        }
        return refresh(customerKey, store, record.accessToken()).accessToken();
    }

    /**
     * Refreshes the customer's session once, however many callers ask at the same time. {@code staleAccessToken} is
     * the token the caller found unusable: when the store already holds another, unexpired one (refreshed meanwhile,
     * here or by another process), that one is used and no refresh is sent.
     */
    WalletCustomerSessionRecord refresh(String customerKey, WalletCustomerTokenStore store, String staleAccessToken) {
        CompletableFuture<WalletCustomerSessionRecord> mine = new CompletableFuture<>();
        CompletableFuture<WalletCustomerSessionRecord> running = inflight.putIfAbsent(customerKey, mine);
        if (running != null) {
            return await(running);
        }
        try {
            WalletCustomerSessionRecord record = store.withLock(customerKey,
                    () -> rotate(customerKey, store, staleAccessToken));
            mine.complete(record);
            return record;
        } catch (RuntimeException | Error failure) {
            mine.completeExceptionally(failure);
            throw failure;
        } finally {
            inflight.remove(customerKey, mine);
        }
    }

    private static WalletCustomerSessionRecord await(CompletableFuture<WalletCustomerSessionRecord> running) {
        try {
            return running.join();
        } catch (CompletionException wrapped) {
            if (wrapped.getCause() instanceof RuntimeException cause) {
                throw cause;
            }
            if (wrapped.getCause() instanceof Error cause) {
                throw cause;
            }
            throw wrapped;
        }
    }

    private WalletCustomerSessionRecord rotate(String customerKey, WalletCustomerTokenStore store,
                                               String staleAccessToken) {
        WalletCustomerSessionRecord current = read(customerKey, store);
        long now = clock.getAsLong();
        if (!current.accessToken().equals(staleAccessToken) && current.expiresAt() > now) {
            return current;
        }
        if (current.refreshExpiresAt() <= now) {
            store.delete(customerKey);
            throw WalletCustomerSessionErrors.missing(customerKey,
                    "The customer session has expired; start a new session.");
        }
        Map<String, Object> issued;
        try {
            issued = refresher.apply(current.refreshToken());
        } catch (LunixiApiException error) {
            if (error.code().map(CustomerSessionErrorCode.REFRESH_IN_PROGRESS::equals).orElse(false)) {
                return awaitOtherRefresh(customerKey, store, current.refreshToken(), error);
            }
            LunixiApiException typed = WalletCustomerSessionErrors.typed(error, customerKey, false);
            if (typed instanceof WalletCustomerSessionException session && session.sessionEnded()) {
                store.delete(customerKey);
            }
            throw typed;
        }
        WalletCustomerSessionRecord record = record(issued, current, clock.getAsLong());
        store.set(customerKey, record);
        return record;
    }

    /**
     * Another process holds the gateway's refresh lock for this session. Never re-send the same refresh token (it may
     * already be rotated, which would revoke the session): wait for the other process to store the new tokens.
     */
    private WalletCustomerSessionRecord awaitOtherRefresh(String customerKey, WalletCustomerTokenStore store,
                                                          String oldRefreshToken, LunixiApiException error) {
        for (long wait : REFRESH_IN_PROGRESS_WAITS_MS) {
            sleeper.accept(wait);
            Optional<WalletCustomerSessionRecord> stored = store.get(customerKey);
            if (stored != null && stored.isPresent() && stored.get().refreshToken() != null
                    && !stored.get().refreshToken().equals(oldRefreshToken)
                    && stored.get().expiresAt() > clock.getAsLong()) {
                return stored.get();
            }
        }
        WalletCustomerSessionException pending = new WalletCustomerSessionException(
                "Another refresh of this customer session is in progress; retry shortly.", error.statusCode(),
                error.code().orElse(null), error.response(), error.requestId().orElse(null), false, customerKey);
        pending.initCause(error);
        throw pending;
    }

    /** The stored record of a complete / refresh answer ({@code data}). */
    static WalletCustomerSessionRecord record(Map<String, ?> issued, WalletCustomerSessionRecord previous, long now) {
        Map<String, ?> data = issued == null ? Map.of() : issued;
        Object access = data.get("accessToken");
        Object refresh = data.get("refreshToken");
        Long expiresIn = whole(data.get("expiresIn"));
        Long refreshExpiresAt = whole(data.get("refreshExpiresAt"));
        if (!(access instanceof String accessToken) || !accessToken.startsWith("at_cust_")
                || !(refresh instanceof String refreshToken) || !refreshToken.startsWith("at_custr_")
                || expiresIn == null || expiresIn <= 0 || refreshExpiresAt == null) {
            throw new LunixiApiException("The customer session answer did not carry customer tokens.", 0, null,
                    null, null);
        }
        String sessionId = data.get("sessionId") instanceof String id ? id
                : previous == null ? null : previous.sessionId();
        return new WalletCustomerSessionRecord(accessToken, refreshToken, sessionId, now + expiresIn,
                refreshExpiresAt);
    }

    private static Long whole(Object value) {
        if (value instanceof Long || value instanceof Integer || value instanceof Short || value instanceof Byte) {
            return ((Number) value).longValue();
        }
        if (value instanceof Double number && Double.isFinite(number)) {
            return (long) Math.floor(number);
        }
        return null;
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new LunixiException("Yenileme beklemesi kesildi / the refresh wait was interrupted.", interrupted);
        }
    }
}
