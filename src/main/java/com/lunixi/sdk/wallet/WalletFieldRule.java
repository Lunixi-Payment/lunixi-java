package com.lunixi.sdk.wallet;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.regex.Pattern;

import com.lunixi.sdk.exception.ConfigurationException;

/**
 * One per-field value check of a wallet route (the gateway DTO rule), run before anything is sent. The Node SDK's
 * {@code rules} entries: {@code pattern} (the whole string must match), {@code min} / {@code max} (string length in
 * UTF-16 code units, as the gateway counts), {@code trim} (the gateway trims the value; the trimmed value is checked
 * and sent), {@code oneOf}, {@code int} (an integer — a number or a digit string — sent as a number) and
 * {@code list} (a list of strings or a comma-separated string, sent comma-separated).
 *
 * <p>Failures are a {@link ConfigurationException} that names the field, never its value (passwords and codes
 * included).
 */
public final class WalletFieldRule {

    private static final Pattern DIGITS = Pattern.compile("^\\d+$");
    private static final long SAFE_INTEGER = 9_007_199_254_740_991L;

    private final Pattern pattern;
    private final Integer min;
    private final Integer max;
    private final boolean trim;
    private final List<String> oneOf;
    private final boolean integer;
    private final boolean list;

    private WalletFieldRule(Pattern pattern, Integer min, Integer max, boolean trim, List<String> oneOf,
                            boolean integer, boolean list) {
        this.pattern = pattern;
        this.min = min;
        this.max = max;
        this.trim = trim;
        this.oneOf = oneOf == null ? null : List.copyOf(oneOf);
        this.integer = integer;
        this.list = list;
    }

    /** @return a string matching {@code pattern} in full */
    public static WalletFieldRule pattern(Pattern pattern) {
        return new WalletFieldRule(pattern, null, null, false, null, false, false);
    }

    /** @return a string of at most {@code max} characters */
    public static WalletFieldRule text(int max) {
        return new WalletFieldRule(null, null, max, false, null, false, false);
    }

    /** @return a string of {@code min}–{@code max} characters */
    public static WalletFieldRule length(int min, int max) {
        return new WalletFieldRule(null, min, max, false, null, false, false);
    }

    /** @return one of the given strings */
    public static WalletFieldRule oneOf(List<String> values) {
        return new WalletFieldRule(null, null, null, false, values, false, false);
    }

    /** @return an integer from {@code min} to {@code max} ({@code null}: unbounded) */
    public static WalletFieldRule integer(Integer min, Integer max) {
        return new WalletFieldRule(null, min, max, false, null, true, false);
    }

    /** @return a list of 1–{@code max} strings, each matching {@code pattern} */
    public static WalletFieldRule list(int max, Pattern pattern) {
        return new WalletFieldRule(pattern, null, max, false, null, false, true);
    }

    /** @return this rule, checked on the trimmed value (which is also the value sent) */
    public WalletFieldRule trimmed() {
        return new WalletFieldRule(pattern, min, max, true, oneOf, integer, list);
    }

    /** @return this rule with a maximum length */
    public WalletFieldRule withMax(int maximum) {
        return new WalletFieldRule(pattern, min, maximum, trim, oneOf, integer, list);
    }

    /** @return the pattern of this rule, or {@code null} */
    public Pattern pattern() {
        return pattern;
    }

    /**
     * Checks a present value.
     *
     * @param label the field name used in the error message ({@code route.field})
     * @param value the value
     * @return the value to send (trimmed text, an integer, a comma-separated list)
     * @throws ConfigurationException when the value breaks the rule
     */
    public Object check(String label, Object value) {
        if (integer) {
            return checkInteger(label, value);
        }
        if (list) {
            return checkList(label, value);
        }
        if (!(value instanceof String text)) {
            throw new ConfigurationException(label + " must be a string.");
        }
        String checked = trim ? text.trim() : text;
        if (min != null && checked.length() < min) {
            throw new ConfigurationException(label + " must be at least " + min + " characters.");
        }
        if (max != null && checked.length() > max) {
            throw new ConfigurationException(label + " must be at most " + max + " characters.");
        }
        if (oneOf != null && !oneOf.contains(checked)) {
            throw new ConfigurationException(label + " must be one of " + String.join(", ", oneOf) + ".");
        }
        if (pattern != null && !pattern.matcher(checked).matches()) {
            throw new ConfigurationException(label + " has an invalid format.");
        }
        return checked;
    }

    private Long checkInteger(String label, Object value) {
        Long number = null;
        if (value instanceof String text && DIGITS.matcher(text).matches() && text.length() <= 16) {
            number = Long.parseLong(text);
        } else if (value instanceof Long || value instanceof Integer || value instanceof Short
                || value instanceof Byte) {
            number = ((Number) value).longValue();
        }
        if (number == null || Math.abs(number) > SAFE_INTEGER || (min != null && number < min)
                || (max != null && number > max)) {
            throw new ConfigurationException(label + " must be an integer" + (min != null ? " " + min : "")
                    + (max != null ? "-" + max : "") + ".");
        }
        return number;
    }

    private String checkList(String label, Object value) {
        List<Object> items = new ArrayList<>();
        if (value instanceof String text) {
            items.addAll(List.of((Object[]) text.split(",", -1)));
        } else if (value instanceof Collection<?> collection) {
            items.addAll(collection);
        } else {
            throw new ConfigurationException(label + " must be a list of 1-" + max + " values.");
        }
        if (items.isEmpty() || (max != null && items.size() > max)) {
            throw new ConfigurationException(label + " must be a list of 1-" + max + " values.");
        }
        List<String> out = new ArrayList<>();
        for (Object item : items) {
            if (!(item instanceof String text) || (pattern != null && !pattern.matcher(text).matches())) {
                throw new ConfigurationException(label + " has an invalid value.");
            }
            out.add(text);
        }
        return String.join(",", out);
    }
}
