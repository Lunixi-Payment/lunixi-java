package com.lunixi.sdk.wallet;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The checks of a wallet route beyond its {@link com.lunixi.sdk.http.Route} row: the Node SDK's {@code requiredQuery},
 * {@code rules}, {@code idempotencyKeyPattern} and {@code passThrough} keys.
 *
 * @param requiredQuery query parameters the gateway requires
 * @param rules         per-field value checks (body and query)
 * @param keyPattern    the format of the {@code Idempotency-Key} when the gateway checks it, or {@code null}
 * @param passThrough   body objects the gateway validates itself (sent as given; must be objects)
 */
public record WalletRouteChecks(List<String> requiredQuery, Map<String, WalletFieldRule> rules, Pattern keyPattern,
                                List<String> passThrough) {

    /** A route without extra checks. */
    public static final WalletRouteChecks NONE = new WalletRouteChecks(List.of(), Map.of(), null, List.of());

    public WalletRouteChecks {
        requiredQuery = requiredQuery == null ? List.of() : List.copyOf(requiredQuery);
        rules = rules == null ? Map.of() : Map.copyOf(rules);
        passThrough = passThrough == null ? List.of() : List.copyOf(passThrough);
    }

    /** @return checks with only field rules */
    public static WalletRouteChecks rules(Map<String, WalletFieldRule> rules) {
        return new WalletRouteChecks(List.of(), rules, null, List.of());
    }

    /** @return these checks with the given required query parameters */
    public WalletRouteChecks withRequiredQuery(String... names) {
        return new WalletRouteChecks(List.of(names), rules, keyPattern, passThrough);
    }

    /** @return these checks with an {@code Idempotency-Key} format */
    public WalletRouteChecks withKeyPattern(Pattern pattern) {
        return new WalletRouteChecks(requiredQuery, rules, pattern, passThrough);
    }

    /** @return these checks with pass-through body objects */
    public WalletRouteChecks withPassThrough(String... fields) {
        return new WalletRouteChecks(requiredQuery, rules, keyPattern, List.of(fields));
    }
}
