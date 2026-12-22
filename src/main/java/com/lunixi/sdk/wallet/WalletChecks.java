package com.lunixi.sdk.wallet;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import com.lunixi.sdk.exception.ConfigurationException;
import com.lunixi.sdk.http.Route;
import com.lunixi.sdk.internal.Checks;

/**
 * Checks shared by the wallet merchant client and the wallet portal client. Every check runs before anything leaves
 * the process and fails with a {@link ConfigurationException} that names the field, never its value (passwords and
 * codes included).
 */
final class WalletChecks {

    private static final Pattern CONTROL = Pattern.compile("[\\x00-\\x1f\\x7f]");
    private static final Pattern IPV4 = Pattern.compile(
            "^(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)(\\.(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)){3}$");
    private static final Pattern IPV6_CHARS = Pattern.compile("^[0-9A-Fa-f:.]{2,45}$");
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private WalletChecks() {
    }

    /**
     * The wire body of a route: known fields only, required fields present, field rules, pass-through objects,
     * amounts as minor-unit digit strings.
     */
    static Map<String, Object> checkBody(String routeName, Route route, WalletRouteChecks checks,
                                         Map<String, ?> body, List<String> amountFields) {
        Map<String, Object> plain = Checks.plainMap(body == null ? Map.of() : body, routeName + " body");
        List<String> unknown = new ArrayList<>();
        for (String key : plain.keySet()) {
            if (!route.bodyFields().contains(key)) {
                unknown.add(key);
            }
        }
        if (!unknown.isEmpty()) {
            throw new ConfigurationException(routeName + " does not accept " + String.join(", ", unknown)
                    + " (the gateway rejects unknown fields).");
        }
        List<String> missing = new ArrayList<>();
        for (String key : route.required()) {
            if (!Checks.present(plain.get(key))) {
                missing.add(key);
            }
        }
        if (!missing.isEmpty()) {
            throw new ConfigurationException(routeName + " requires " + String.join(", ", missing) + ".");
        }
        applyRules(routeName, checks, plain);
        for (String field : checks.passThrough()) {
            if (plain.containsKey(field) && !(plain.get(field) instanceof Map<?, ?>)) {
                throw new ConfigurationException(routeName + "." + field + " must be an object (a map).");
            }
        }
        for (String field : amountFields) {
            if (plain.containsKey(field)) {
                plain.put(field, requireAmount(routeName + "." + field, plain.get(field)));
            }
        }
        return plain;
    }

    /** Applies the route's field rules, in place, to the fields that are present. */
    static void applyRules(String routeName, WalletRouteChecks checks, Map<String, Object> values) {
        for (Map.Entry<String, WalletFieldRule> rule : checks.rules().entrySet()) {
            Object value = values.get(rule.getKey());
            if (value != null) {
                values.put(rule.getKey(), rule.getValue().check(routeName + "." + rule.getKey(), value));
            }
        }
    }

    /**
     * The accepted query parameters of a route, in table order: unknown filters are refused, the required ones must
     * be present, field rules are applied and lists are sent comma-separated.
     */
    static Map<String, String> pickQuery(String routeName, Route route, WalletRouteChecks checks,
                                         Map<String, ?> filters) {
        List<String> unknown = new ArrayList<>();
        for (Map.Entry<String, ?> entry : filters.entrySet()) {
            if (!route.query().contains(entry.getKey()) && entry.getValue() != null) {
                unknown.add(entry.getKey());
            }
        }
        if (!unknown.isEmpty()) {
            throw new ConfigurationException(routeName + " does not accept the filter(s) "
                    + String.join(", ", unknown) + ".");
        }
        Map<String, Object> picked = new LinkedHashMap<>();
        for (String key : route.query()) {
            Object value = filters.get(key);
            if (value != null && !"".equals(value)) {
                picked.put(key, value);
            }
        }
        List<String> missing = new ArrayList<>();
        for (String key : checks.requiredQuery()) {
            if (!picked.containsKey(key)) {
                missing.add(key);
            }
        }
        if (!missing.isEmpty()) {
            throw new ConfigurationException(routeName + " requires " + String.join(", ", missing) + ".");
        }
        applyRules(routeName, checks, picked);
        Map<String, String> query = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : picked.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof Collection<?> list) {
                List<String> parts = new ArrayList<>();
                list.forEach(part -> parts.add(String.valueOf(part)));
                value = parts.isEmpty() ? null : String.join(",", parts);
            }
            if (value != null && !"".equals(value)) {
                query.put(entry.getKey(), String.valueOf(value));
            }
        }
        return query;
    }

    /** Minor units only: a canonical digit string of at most 18 digits; a JSON number is refused. */
    static String requireAmount(String label, Object value) {
        String text;
        try {
            text = Checks.minor(value, label, true);
        } catch (ConfigurationException notMinor) {
            text = null;
        }
        if (text == null || !WalletRoutes.AMOUNT_PATTERN.matcher(text).matches()) {
            throw new ConfigurationException(label + " must be minor units as a digit string (e.g. \"12550\" for "
                    + "125.50).");
        }
        return text;
    }

    /** The trimmed key: 1–128 characters without control characters, or matching {@code pattern} when given. */
    static String requireIdempotencyKey(String routeName, String key, Pattern pattern) {
        String value = key == null ? "" : key.trim();
        if (value.isEmpty()) {
            throw new ConfigurationException("A stable Idempotency-Key is required for " + routeName
                    + ". Reuse the same key when retrying the same operation.");
        }
        if (pattern != null) {
            if (!pattern.matcher(value).matches()) {
                throw new ConfigurationException("Idempotency-Key for " + routeName + " has an invalid format.");
            }
            return value;
        }
        if (value.length() > WalletRoutes.IDEMPOTENCY_KEY_MAX || CONTROL.matcher(value).find()) {
            throw new ConfigurationException("Idempotency-Key must be 1-" + WalletRoutes.IDEMPOTENCY_KEY_MAX
                    + " characters without control characters.");
        }
        return value;
    }

    /**
     * {@code X-Lunixi-End-User-Ip}: the end user's IP as you saw it (IPv4 or IPv6 literal), a signal only. Never
     * resolved: a host name is refused without a DNS lookup.
     */
    static String requireEndUserIp(String value) {
        String text = value == null ? "" : value.trim();
        if (IPV4.matcher(text).matches()) {
            return text;
        }
        if (text.contains(":") && IPV6_CHARS.matcher(text).matches()) {
            try {
                // A literal containing ':' is parsed as an IPv6 address, never looked up.
                InetAddress.getByName(text);
                return text;
            } catch (UnknownHostException | SecurityException invalid) {
                // fall through
            }
        }
        throw new ConfigurationException("endUserIp must be an IPv4 or IPv6 address.");
    }

    /**
     * {@code phone} is required for PERSONAL. A BUSINESS end user may be opened without it; then
     * {@code externalCustomerId} is required (the wallet cannot be found by phone).
     */
    static void checkEndUserPhone(String routeName, Map<String, Object> plain) {
        if (plain.get("phone") instanceof String phone && !phone.isBlank()) {
            return;
        }
        Object accountType = plain.get("accountType");
        if (!WalletValues.AccountType.BUSINESS.equals(accountType)) {
            throw new ConfigurationException(routeName + " requires phone for accountType " + accountType + ".");
        }
        if (!(plain.get("externalCustomerId") instanceof String external) || external.isBlank()) {
            throw new ConfigurationException(routeName
                    + " requires externalCustomerId for a BUSINESS end user without phone.");
        }
    }

    /**
     * {@code customerContact: {email}} pins the address the customer session code goes to; it cannot be changed
     * through the API later. The gateway requires {@code externalCustomerId} and {@code accountType: PERSONAL} with it
     * (400 {@code WALLET_VALIDATION}). The e-mail syntax itself is the gateway's call.
     */
    static Map<String, Object> checkCustomerContact(String routeName, Map<String, Object> plain) {
        Object contact = plain.get("customerContact");
        if (!(contact instanceof Map<?, ?>)) {
            throw new ConfigurationException(routeName + ".customerContact must be an object (a map).");
        }
        Map<String, Object> fields = Checks.plainMap(contact, routeName + ".customerContact");
        List<String> unknown = new ArrayList<>();
        for (String key : fields.keySet()) {
            if (!WalletValues.CUSTOMER_CONTACT_FIELDS.contains(key)) {
                unknown.add(key);
            }
        }
        if (!unknown.isEmpty()) {
            throw new ConfigurationException(routeName + ".customerContact does not accept "
                    + String.join(", ", unknown) + " (only "
                    + String.join(", ", WalletValues.CUSTOMER_CONTACT_FIELDS) + ").");
        }
        String email = fields.get("email") instanceof String text ? text.trim() : "";
        if (email.isEmpty() || email.length() > WalletValues.CUSTOMER_CONTACT_EMAIL_MAX
                || !EMAIL.matcher(email).matches()) {
            throw new ConfigurationException(routeName + ".customerContact.email must be an e-mail address of at "
                    + "most " + WalletValues.CUSTOMER_CONTACT_EMAIL_MAX + " characters.");
        }
        if (!(plain.get("externalCustomerId") instanceof String external) || external.isBlank()) {
            throw new ConfigurationException(routeName + " requires externalCustomerId with customerContact.");
        }
        if (!WalletValues.AccountType.PERSONAL.equals(plain.get("accountType"))) {
            throw new ConfigurationException(routeName + " takes customerContact only with accountType PERSONAL.");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("email", email);
        return out;
    }
}
