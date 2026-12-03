package com.lunixi.sdk.wallet;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** A process-local {@link WalletCustomerTokenStore} for tests and single-process servers; thread-safe. */
public final class InMemoryWalletCustomerTokenStore implements WalletCustomerTokenStore {

    private final Map<String, WalletCustomerSessionRecord> records = new ConcurrentHashMap<>();

    @Override
    public Optional<WalletCustomerSessionRecord> get(String customerKey) {
        return Optional.ofNullable(records.get(customerKey));
    }

    @Override
    public void set(String customerKey, WalletCustomerSessionRecord record) {
        records.put(customerKey, record);
    }

    @Override
    public void delete(String customerKey) {
        records.remove(customerKey);
    }
}
