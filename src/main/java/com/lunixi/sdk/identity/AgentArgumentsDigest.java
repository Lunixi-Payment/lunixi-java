package com.lunixi.sdk.identity;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.lunixi.sdk.exception.ConfigurationException;

/**
 * The tool arguments digest of {@link IdentityAgentsClient#argumentsDigest(Object)}: {@code "sha256:"} and the
 * lowercase hex SHA-256 of the UTF-8 bytes of the canonical JSON of the value.
 *
 * <p>Canonical JSON is RFC 8785 restricted to integers, written by hand (no serializer defaults): object members
 * sorted by key in UTF-16 code-unit order ({@link String#compareTo}), no whitespace, strings escaped only for
 * {@code "}, {@code \} and control characters below U+0020 ({@code \b \t \n \f \r} short forms, other controls as
 * lowercase {@code &#92;u00xx}; everything else raw), {@code true} / {@code false} / {@code null}, and integers whose
 * magnitude is at most 2^53 - 1 as plain decimal. Anything else fails with a {@link ConfigurationException} that
 * names no value.
 */
final class AgentArgumentsDigest {

    /** Largest integer every JSON implementation reads exactly (2^53 - 1). */
    static final long MAX_SAFE_INTEGER = 9_007_199_254_740_991L;

    private static final BigInteger MAX_SAFE = BigInteger.valueOf(MAX_SAFE_INTEGER);
    private static final BigInteger MIN_SAFE = MAX_SAFE.negate();
    private static final char[] HEX = "0123456789abcdef".toCharArray();
    private static final String UNSUPPORTED = "argumentsDigest accepts objects with string keys, lists, strings, "
            + "booleans, null and integers from -9007199254740991 to 9007199254740991; pass amounts and decimals as "
            + "strings.";

    private AgentArgumentsDigest() {
    }

    static String digest(Object value) {
        byte[] canonical = canonical(value).getBytes(StandardCharsets.UTF_8);
        MessageDigest sha256;
        try {
            sha256 = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException missing) {
            throw new IllegalStateException("SHA-256 is not available in this Java runtime.", missing);
        }
        byte[] hash = sha256.digest(canonical);
        StringBuilder out = new StringBuilder("sha256:".length() + hash.length * 2).append("sha256:");
        for (byte b : hash) {
            out.append(HEX[(b >> 4) & 0x0f]).append(HEX[b & 0x0f]);
        }
        return out.toString();
    }

    /** The canonical JSON text of the value. */
    static String canonical(Object value) {
        StringBuilder out = new StringBuilder();
        write(value, out, Collections.newSetFromMap(new IdentityHashMap<>()));
        return out.toString();
    }

    private static ConfigurationException unsupported() {
        return new ConfigurationException(UNSUPPORTED);
    }

    private static void write(Object value, StringBuilder out, Set<Object> open) {
        if (value == null) {
            out.append("null");
        } else if (value instanceof Boolean flag) {
            out.append(flag ? "true" : "false");
        } else if (value instanceof CharSequence text) {
            string(text.toString(), out);
        } else if (value instanceof Number number) {
            out.append(integer(number));
        } else if (value instanceof Map<?, ?> map) {
            enter(value, open);
            object(map, out, open);
            open.remove(value);
        } else if (value instanceof Collection<?> list) {
            enter(value, open);
            array(list, out, open);
            open.remove(value);
        } else if (value instanceof Object[] items) {
            enter(value, open);
            array(Arrays.asList(items), out, open);
            open.remove(value);
        } else {
            throw unsupported();
        }
    }

    /** A value that contains itself has no JSON form. */
    private static void enter(Object value, Set<Object> open) {
        if (!open.add(value)) {
            throw unsupported();
        }
    }

    private static void object(Map<?, ?> map, StringBuilder out, Set<Object> open) {
        List<String> keys = new ArrayList<>(map.size());
        for (Object key : map.keySet()) {
            if (!(key instanceof String text)) {
                throw unsupported();
            }
            keys.add(text);
        }
        // String.compareTo compares UTF-16 code units, the order RFC 8785 asks for.
        Collections.sort(keys);
        out.append('{');
        for (int index = 0; index < keys.size(); index++) {
            if (index > 0) {
                out.append(',');
            }
            String key = keys.get(index);
            string(key, out);
            out.append(':');
            write(map.get(key), out, open);
        }
        out.append('}');
    }

    private static void array(Collection<?> list, StringBuilder out, Set<Object> open) {
        out.append('[');
        boolean first = true;
        for (Object item : list) {
            if (!first) {
                out.append(',');
            }
            first = false;
            write(item, out, open);
        }
        out.append(']');
    }

    /**
     * A whole number within the safe range, decided by value, not by type: {@code 1.0} is {@code 1}, {@code 1e3} is
     * {@code 1000}, {@code -0.0} is {@code 0}; a fractional part is refused, nothing is rounded.
     */
    private static String integer(Number number) {
        BigInteger exact;
        if (number instanceof Byte || number instanceof Short || number instanceof Integer
                || number instanceof Long) {
            exact = BigInteger.valueOf(number.longValue());
        } else if (number instanceof BigInteger big) {
            exact = big;
        } else if (number instanceof BigDecimal decimal) {
            exact = integral(decimal);
        } else if (number instanceof Double || number instanceof Float) {
            double real = number.doubleValue();
            if (Double.isNaN(real) || Double.isInfinite(real)) {
                throw unsupported();
            }
            exact = integral(BigDecimal.valueOf(real));
        } else {
            throw unsupported();
        }
        if (exact.compareTo(MAX_SAFE) > 0 || exact.compareTo(MIN_SAFE) < 0) {
            throw unsupported();
        }
        return exact.toString();
    }

    private static BigInteger integral(BigDecimal decimal) {
        try {
            return decimal.toBigIntegerExact();
        } catch (ArithmeticException fraction) {
            throw unsupported();
        }
    }

    /** RFC 8785 string: only {@code "}, {@code \} and controls below U+0020 are escaped; the rest is raw UTF-8. */
    private static void string(String text, StringBuilder out) {
        out.append('"');
        for (int index = 0; index < text.length(); index++) {
            char c = text.charAt(index);
            if (Character.isHighSurrogate(c)) {
                if (index + 1 >= text.length() || !Character.isLowSurrogate(text.charAt(index + 1))) {
                    throw unsupported();
                }
                out.append(c).append(text.charAt(++index));
                continue;
            }
            if (Character.isLowSurrogate(c)) {
                throw unsupported();
            }
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\b' -> out.append("\\b");
                case '\t' -> out.append("\\t");
                case '\n' -> out.append("\\n");
                case '\f' -> out.append("\\f");
                case '\r' -> out.append("\\r");
                default -> {
                    if (c < 0x20) {
                        out.append("\\u00").append(HEX[c >> 4]).append(HEX[c & 0x0f]);
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        out.append('"');
    }
}
