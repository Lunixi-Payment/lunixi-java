package com.lunixi.sdk.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.lunixi.sdk.exception.ConfigurationException;
import com.lunixi.sdk.json.Json;

/**
 * {@link IdentityAgentsClient#argumentsDigest(Object)} against the shared vectors
 * ({@code contracts/vectors/identity-arguments-digest.json}; a byte-identical copy in {@code src/test/resources} keeps
 * the suite runnable outside the monorepo). Every value here is made up.
 */
class IdentityAgentArgumentsDigestTest {

    private static final List<String> VECTOR_PATHS = List.of(
            "src/test/resources/identity-arguments-digest.json",
            "../contracts/vectors/identity-arguments-digest.json");

    @SuppressWarnings("unchecked")
    static Map<String, Object> vectors() throws IOException {
        for (String candidate : VECTOR_PATHS) {
            Path path = Path.of(candidate);
            if (Files.isRegularFile(path)) {
                return Json.parseObject(Files.readString(path, StandardCharsets.UTF_8));
            }
        }
        throw new IOException("identity-arguments-digest.json not found in " + VECTOR_PATHS);
    }

    static String refused(Object value) {
        return assertThrows(ConfigurationException.class, () -> IdentityAgentsClient.argumentsDigest(value))
                .getMessage();
    }

    @Test
    @SuppressWarnings("unchecked")
    void everySharedVectorMatches() throws IOException {
        List<Object> vectors = (List<Object>) vectors().get("vectors");
        assertFalse(vectors.isEmpty());
        for (Object entry : vectors) {
            Map<String, Object> vector = (Map<String, Object>) entry;
            String name = String.valueOf(vector.get("name"));
            assertEquals(vector.get("canonical"), AgentArgumentsDigest.canonical(vector.get("value")), name);
            assertEquals(vector.get("digest"), IdentityAgentsClient.argumentsDigest(vector.get("value")), name);
        }
    }

    static final String WHOLE_JSON = "{\"n\":1.0,\"m\":-0.0,\"k\":1e3}";
    static final String WHOLE_CANONICAL = "{\"k\":1000,\"m\":0,\"n\":1}";
    static final String WHOLE_DIGEST = "sha256:32bf1dbb47e6334a2af3d7753a9e73ecd26c7982d79969fb9fe220fa19854427";

    @Test
    @SuppressWarnings("unchecked")
    void wholeValuedNumbersAreIntegers() throws IOException {
        Object parsed = Json.parse(WHOLE_JSON);
        assertEquals(WHOLE_CANONICAL, AgentArgumentsDigest.canonical(parsed));
        assertEquals(WHOLE_DIGEST, IdentityAgentsClient.argumentsDigest(parsed));
        Object equivalent = vectors().get("equivalent");
        if (equivalent instanceof List<?> entries) {
            for (Object entry : entries) {
                Map<String, Object> vector = (Map<String, Object>) entry;
                Object value = Json.parse((String) vector.get("json"));
                String name = String.valueOf(vector.get("name"));
                assertEquals(vector.get("canonical"), AgentArgumentsDigest.canonical(value), name);
                assertEquals(vector.get("digest"), IdentityAgentsClient.argumentsDigest(value), name);
            }
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void everyRejectedInputFailsWithoutNamingTheValue() throws IOException {
        List<Object> rejected = (List<Object>) vectors().get("rejected");
        assertFalse(rejected.isEmpty());
        for (Object entry : rejected) {
            Map<String, Object> vector = (Map<String, Object>) entry;
            String message = refused(Json.parse((String) vector.get("json")));
            assertTrue(message.contains("pass amounts and decimals as strings"), String.valueOf(vector.get("name")));
            assertFalse(message.contains("12.5") || message.contains("1e-7") || message.contains("9007199254740993"),
                    message);
        }
    }

    @Test
    void keyOrderIsUtf16AndInsertionOrderDoesNotMatter() {
        Map<String, Object> first = new LinkedHashMap<>();
        first.put("b", 1);
        first.put("a", "x");
        Map<String, Object> second = new HashMap<>();
        second.put("a", "x");
        second.put("b", 1L);
        assertEquals("{\"a\":\"x\",\"b\":1}", AgentArgumentsDigest.canonical(first));
        assertEquals(IdentityAgentsClient.argumentsDigest(first), IdentityAgentsClient.argumentsDigest(second));
        Map<String, Object> mixed = new LinkedHashMap<>();
        mixed.put("דּ", 1);
        mixed.put("😀", 2);
        assertEquals("{\"😀\":2,\"דּ\":1}", AgentArgumentsDigest.canonical(mixed));
    }

    @Test
    void stringsEscapeOnlyQuotesBackslashesAndControls() {
        assertEquals("\"\\u0000\\u001f\\b\\t\\n\\f\\r\\\"\\\\\u007f<>&+/é\"",
                AgentArgumentsDigest.canonical("\u0000\u001f\b\t\n\f\r\"\\\u007f<>&+/é"));
    }

    @Test
    void integersListsAndArraysAreAccepted() {
        assertEquals("[1,2,3,-4,5,6,7,0,null,true]", AgentArgumentsDigest.canonical(Arrays.asList(
                (byte) 1, (short) 2, 3, -4L, BigInteger.valueOf(5), new BigDecimal("6.00"), 7.0d, -0.0d, null, true)));
        assertEquals("[\"a\",9007199254740991]",
                AgentArgumentsDigest.canonical(new Object[] {"a", 9_007_199_254_740_991L}));
        assertTrue(IdentityAgentsClient.argumentsDigest(Map.of()).matches("^sha256:[0-9a-f]{64}$"));
    }

    @Test
    void unsupportedValuesFail() {
        assertTrue(refused(12.5d).contains("pass amounts and decimals as strings"));
        refused(new BigDecimal("0.1"));
        refused(Double.NaN);
        refused(Double.POSITIVE_INFINITY);
        refused(Float.NEGATIVE_INFINITY);
        refused(9_007_199_254_740_992L);
        refused(-9_007_199_254_740_992L);
        refused(BigInteger.TWO.pow(64));
        refused(new Object());
        refused(Map.of(1, "numeric key"));
        refused("\uD83D");
        List<Object> loop = new ArrayList<>();
        loop.add(loop);
        refused(loop);
    }
}
