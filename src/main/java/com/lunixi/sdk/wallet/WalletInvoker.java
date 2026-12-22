package com.lunixi.sdk.wallet;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.lunixi.sdk.exception.ConfigurationException;
import com.lunixi.sdk.http.Route;
import com.lunixi.sdk.internal.ApiClient;
import com.lunixi.sdk.internal.Checks;
import com.lunixi.sdk.internal.RequestOptions;

/**
 * Sends one route of {@link WalletRoutes}, signed. The body and query are checked against the route before anything
 * leaves the process: an unknown field, a missing required field, a value a field rule refuses
 * ({@link WalletRoutes#checks}), an amount that is not a minor-unit digit string or a missing {@code Idempotency-Key}
 * is a {@link ConfigurationException}, not a 400 from the gateway.
 */
final class WalletInvoker {

    private static final String IMAGE_ACCEPT = "image/svg+xml, image/png, application/json";

    private final ApiClient api;

    WalletInvoker(ApiClient api) {
        this.api = api;
    }

    /** A route without body, query or key. */
    Map<String, Object> call(String routeName, Map<String, String> path) {
        return call(routeName, path, null, null, null);
    }

    /**
     * @param routeName      the route name in {@link WalletRoutes#ROUTES}
     * @param path           the path parameters
     * @param query          the query filters, or {@code null}
     * @param body           the body map, or {@code null}
     * @param idempotencyKey the key, or {@code null}
     * @return the decoded envelope
     */
    Map<String, Object> call(String routeName, Map<String, String> path, Map<String, ?> query, Map<String, ?> body,
                             String idempotencyKey) {
        return call(routeName, path, query, body, idempotencyKey, Extra.NONE);
    }

    /**
     * Per-call transport options of a route.
     *
     * @param endUserIp sent as {@code X-Lunixi-End-User-Ip} (validated), or {@code null}
     * @param once      send once, without the transport's automatic retry
     * @param reauth    answer a {@code 401} by re-authenticating once
     */
    record Extra(String endUserIp, boolean once, boolean reauth) {
        static final Extra NONE = new Extra(null, false, true);
    }

    /** {@link #call(String, Map, Map, Map, String)} with transport options. */
    Map<String, Object> call(String routeName, Map<String, String> path, Map<String, ?> query, Map<String, ?> body,
                             String idempotencyKey, Extra extra) {
        Route route = WalletRoutes.route(routeName);
        WalletRouteChecks checks = WalletRoutes.checks(routeName);
        String filled = route.fill(path);
        RequestOptions.Builder options = options(routeName, route, checks, query, idempotencyKey);
        if (extra.endUserIp() != null) {
            options.endUserIp(WalletChecks.requireEndUserIp(extra.endUserIp()));
        }
        options.retry(!extra.once()).reauth(extra.reauth());
        Object payload = route.hasBody() ? checkBody(routeName, route, body == null ? Map.of() : body) : null;
        return api.request(route.method(), filled, payload, options.build());
    }

    /** A binary route ({@link Route#binary()}): the answer's bytes. */
    ApiClient.Binary binary(String routeName, Map<String, String> path, Map<String, ?> query) {
        Route route = WalletRoutes.route(routeName);
        String filled = route.fill(path);
        return api.requestBinary(route.method(), filled, IMAGE_ACCEPT,
                options(routeName, route, WalletRoutes.checks(routeName), query, null).build());
    }

    private static RequestOptions.Builder options(String routeName, Route route, WalletRouteChecks checks,
                                                  Map<String, ?> query, String idempotencyKey) {
        RequestOptions.Builder options = RequestOptions.builder().stepUp(true);
        if (query != null) {
            WalletChecks.pickQuery(routeName, route, checks, query).forEach(options::query);
        } else if (!checks.requiredQuery().isEmpty()) {
            throw new ConfigurationException(routeName + " requires " + String.join(", ", checks.requiredQuery())
                    + ".");
        }
        if (route.idempotencyKey()) {
            options.idempotencyKey(WalletChecks.requireIdempotencyKey(routeName, idempotencyKey, checks.keyPattern()));
        } else if (idempotencyKey != null) {
            if (route.keyRule() != Route.KeyRule.OPTIONAL) {
                throw new ConfigurationException(routeName + " does not take an Idempotency-Key.");
            }
            options.idempotencyKey(WalletChecks.requireIdempotencyKey(routeName, idempotencyKey, checks.keyPattern()));
        }
        return options;
    }

    static Map<String, Object> checkBody(String routeName, Route route, Map<String, ?> body) {
        Map<String, Object> plain = WalletChecks.checkBody(routeName, route, WalletRoutes.checks(routeName), body,
                WalletRoutes.AMOUNT_FIELDS);
        WalletRoutes.NestedFields nested = WalletRoutes.NESTED_FIELDS.get(routeName);
        if (nested != null) {
            plain.put(nested.field(), checkRows(routeName + "." + nested.field(), nested, plain.get(nested.field())));
        }
        if (plain.containsKey("customerContact")) {
            plain.put("customerContact", WalletChecks.checkCustomerContact(routeName, plain));
        }
        if ("createEndUser".equals(routeName)) {
            WalletChecks.checkEndUserPhone(routeName, plain);
        }
        return plain;
    }

    private static List<Map<String, Object>> checkRows(String label, WalletRoutes.NestedFields spec, Object rows) {
        if (!(rows instanceof Collection<?> list) || list.isEmpty()) {
            throw new ConfigurationException(label + " must be a non-empty list.");
        }
        List<Map<String, Object>> out = new ArrayList<>();
        int index = 0;
        for (Object row : list) {
            String rowLabel = label + "[" + index++ + "]";
            Map<String, Object> plain = Checks.plainMap(row, rowLabel);
            List<String> unknown = new ArrayList<>();
            for (String key : plain.keySet()) {
                if (!spec.required().contains(key) && !spec.optional().contains(key)) {
                    unknown.add(key);
                }
            }
            if (!unknown.isEmpty()) {
                throw new ConfigurationException(rowLabel + " does not accept " + String.join(", ", unknown) + ".");
            }
            List<String> missing = new ArrayList<>();
            for (String key : spec.required()) {
                if (!Checks.present(plain.get(key))) {
                    missing.add(key);
                }
            }
            if (!missing.isEmpty()) {
                throw new ConfigurationException(rowLabel + " requires " + String.join(", ", missing) + ".");
            }
            if (plain.containsKey("amount")) {
                plain.put("amount", WalletChecks.requireAmount(rowLabel + ".amount", plain.get("amount")));
            }
            out.add(plain);
        }
        return out;
    }

    /** The complete DTOs require {@code operationId} in the body as well; the path wins on the server. */
    static Map<String, Object> withOperationId(String operationId, Map<String, ?> request) {
        Map<String, Object> body = request == null ? new LinkedHashMap<>() : Checks.plainMap(request, "request");
        Object given = body.get("operationId");
        if (given != null && !given.equals(operationId)) {
            throw new ConfigurationException("operationId in the body must match the operation being completed.");
        }
        body.put("operationId", operationId);
        return body;
    }

    /** A map of the non-null values, in the given order (pairs of name and value). */
    static Map<String, Object> compact(Object... pairs) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            if (pairs[i + 1] != null) {
                out.put((String) pairs[i], pairs[i + 1]);
            }
        }
        return out;
    }

    /** One path parameter. */
    static Map<String, String> path(String name, String value) {
        Map<String, String> out = new LinkedHashMap<>();
        out.put(name, value);
        return out;
    }
}
