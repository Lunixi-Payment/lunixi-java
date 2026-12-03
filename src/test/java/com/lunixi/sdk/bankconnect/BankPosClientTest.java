package com.lunixi.sdk.bankconnect;

import static com.lunixi.sdk.bankconnect.BankConnectClientTest.BASE;
import static com.lunixi.sdk.bankconnect.BankConnectClientTest.GATEWAY;
import static com.lunixi.sdk.bankconnect.BankConnectClientTest.assertSigned;
import static com.lunixi.sdk.bankconnect.BankConnectClientTest.map;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.lunixi.sdk.LunixiClient;
import com.lunixi.sdk.LunixiConfig;
import com.lunixi.sdk.auth.Ed25519KeyPair;
import com.lunixi.sdk.exception.ConfigurationException;
import com.lunixi.sdk.exception.WebhookVerificationException;
import com.lunixi.sdk.support.RecordingTransport;
import com.lunixi.sdk.support.SignedWebhooks;

/** POS accounts: signed reads, paths, the filter rules (92 days, value dates, type, card brand), sync, webhook. */
class BankPosClientTest {

    static final String POS = BASE + "/pos-accounts";
    static final String PAGE = "{\"status\":\"success\",\"data\":{\"items\":[{\"acquiringAccountId\":\"pa1\"}]},"
            + "\"pageInfo\":{\"hasMore\":true,\"nextCursor\":\"c2\"}}";
    static final String LAST_PAGE = "{\"status\":\"success\",\"data\":{\"items\":[{\"acquiringAccountId\":\"pa2\"}]},"
            + "\"pageInfo\":{\"hasMore\":false,\"nextCursor\":null}}";

    RecordingTransport transport = new RecordingTransport("/api/v1/auth/token", "fixture-only");

    BankPosClient client() {
        return LunixiClient.create(LunixiConfig.builder().baseUrl(GATEWAY).keyId("test-key")
                .privateKey(Ed25519KeyPair.generate().privateKeyPem()).transport(transport).maxRetries(0)
                .build()).bankConnect().posAccounts();
    }

    void assertNothingSent() {
        assertTrue(transport.apiCalls().isEmpty(), "no request may be sent");
    }

    @Test
    void accountReadsAreSignedGets() {
        BankPosClient pos = client();
        transport.enqueue(200, PAGE);
        transport.enqueue(200, "{\"status\":\"success\",\"data\":{\"acquiringAccountId\":\"pa 1\",\"name\":null}}");
        transport.enqueue(200, PAGE);
        BankConnectPage page = pos.listAccounts(map("connectionId", " conn_1 ", "limit", 10));
        assertEquals("pa1", page.items().get(0).get("acquiringAccountId"));
        assertEquals("c2", page.nextCursor().orElseThrow());
        Map<String, Object> account = pos.getAccount("pa 1");
        assertEquals("pa 1", account.get("acquiringAccountId"));
        assertNull(account.get("name"));
        pos.listTerminals("pa1", map("cursor", "c2"));
        List<RecordingTransport.Call> calls = transport.apiCalls();
        assertEquals(POS + "?limit=10&connectionId=conn_1", calls.get(0).url);
        assertEquals(POS + "/pa%201", calls.get(1).url);
        assertEquals(POS + "/pa1/terminals?cursor=c2", calls.get(2).url);
        for (RecordingTransport.Call call : calls) {
            assertEquals("GET", call.method);
            assertNull(call.body);
            assertSigned(call);
        }
    }

    @Test
    void transactionFiltersAreSentInTableOrder() {
        BankPosClient pos = client();
        transport.enqueue(200, PAGE);
        pos.listTransactions("pa1", map("provisional", false, "maxAmountMinor", "500000", "minAmountMinor", "0",
                "cardBrand", " visa ", "type", List.of(BankConnectValues.PosTransactionType.SALE,
                        BankConnectValues.PosTransactionType.REFUND), "to", "2026-12-01T00:00:00+03:00", "from",
                Instant.parse("2026-11-01T00:00:00Z"), "terminalId", "t1", "limit", 50));
        RecordingTransport.Call call = transport.onlyApiCall();
        assertEquals(POS + "/pa1/transactions?limit=50&terminalId=t1&from=2026-11-01T00%3A00%3A00Z"
                + "&to=2026-12-01T00%3A00%3A00%2B03%3A00&type=SALE%2CREFUND&cardBrand=visa&minAmountMinor=0"
                + "&maxAmountMinor=500000&provisional=false", call.url);
        assertSigned(call);
    }

    @Test
    void ninetyTwoDaysIsTheWidestTransactionWindow() {
        BankPosClient pos = client();
        transport.enqueue(200, PAGE);
        Instant from = Instant.parse("2026-01-01T00:00:00Z");
        pos.listTransactions("pa1", map("from", from, "to", from.plus(92, ChronoUnit.DAYS)));
        assertEquals(1, transport.apiCalls().size());
        assertThrows(ConfigurationException.class, () -> pos.listTransactions("pa1", map("from", from, "to",
                from.plus(93, ChronoUnit.DAYS))));
    }

    @Test
    void transactionFilterRulesFailBeforeSending() {
        BankPosClient pos = client();
        List<Map<String, Object>> bad = new ArrayList<>();
        bad.add(map("accountId", "a1"));
        bad.add(map("limit", 0));
        bad.add(map("limit", 101));
        bad.add(map("type", "PAYMENT"));
        bad.add(map("type", List.of("SALE", "CASH")));
        bad.add(map("cardBrand", "VISA-1"));
        bad.add(map("cardBrand", "A".repeat(17)));
        bad.add(map("minAmountMinor", "-1"));
        bad.add(map("minAmountMinor", 100L));
        bad.add(map("minAmountMinor", "500", "maxAmountMinor", "100"));
        bad.add(map("provisional", "true"));
        bad.add(map("from", "2026-11-02T00:00:00Z", "to", "2026-11-01T00:00:00Z"));
        bad.add(map("from", 20261101));
        bad.add(map("terminalId", " "));
        for (Map<String, Object> filters : bad) {
            assertThrows(ConfigurationException.class, () -> pos.listTransactions("pa1", filters),
                    filters.toString());
        }
        assertThrows(ConfigurationException.class, () -> pos.listTransactions(" ", map()));
        assertThrows(ConfigurationException.class, () -> pos.listAccounts(map("terminalId", "t1")));
        assertThrows(ConfigurationException.class, () -> pos.listTerminals("pa1", map("connectionId", "c1")));
        assertNothingSent();
    }

    @Test
    void statementTakesValueDates() {
        BankPosClient pos = client();
        transport.enqueue(200, PAGE);
        pos.listStatement("pa1", map("from", "2026-12-01", "to", " 2026-12-31 ", "terminalId", "t1"));
        assertEquals(POS + "/pa1/statement?terminalId=t1&from=2026-12-01&to=2026-12-31",
                transport.onlyApiCall().url);
        assertThrows(ConfigurationException.class, () -> pos.listStatement("pa1",
                map("from", "2026-12-01T00:00:00Z")));
        assertThrows(ConfigurationException.class, () -> pos.listStatement("pa1",
                map("to", Instant.parse("2026-12-01T00:00:00Z"))));
        assertThrows(ConfigurationException.class, () -> pos.listStatement("pa1", map("type", "SALE")));
        assertEquals(1, transport.apiCalls().size());
    }

    @Test
    void daySummaryAndSync() {
        BankPosClient pos = client();
        transport.enqueue(200, "{\"status\":\"success\",\"data\":{\"businessDate\":\"2026-12-01\","
                + "\"status\":\"COMPLETE\",\"netAmountMinor\":\"120000\"}}");
        transport.enqueue(202, "{\"status\":\"success\",\"data\":{\"acquiringAccountId\":\"pa1\","
                + "\"syncStatus\":\"SCHEDULED\",\"scheduledAt\":\"2026-12-01T10:00:00Z\",\"coalesced\":true}}");
        Map<String, Object> day = pos.getDaySummary("pa1", "2026-12-01");
        assertEquals(BankConnectValues.PosDayStatus.COMPLETE, day.get("status"));
        Map<String, Object> sync = pos.requestSync("pa1");
        assertEquals(BankConnectValues.SyncStatus.SCHEDULED, sync.get("syncStatus"));
        assertEquals(Boolean.TRUE, sync.get("coalesced"));
        List<RecordingTransport.Call> calls = transport.apiCalls();
        assertEquals(POS + "/pa1/days/2026-12-01", calls.get(0).url);
        assertEquals("POST", calls.get(1).method);
        assertEquals(POS + "/pa1/sync", calls.get(1).url);
        assertNull(calls.get(1).body, "sync has no body");
        assertNull(calls.get(1).headers.get("Idempotency-Key"));
        calls.forEach(BankConnectClientTest::assertSigned);
        assertThrows(ConfigurationException.class, () -> pos.getDaySummary("pa1", "01.12.2026"));
        assertThrows(ConfigurationException.class, () -> pos.getDaySummary("pa1", null));
        assertThrows(ConfigurationException.class, () -> pos.requestSync(""));
        assertEquals(2, transport.apiCalls().size());
    }

    @Test
    void iterateFollowsTheCursorWithThePosAccount() {
        BankPosClient pos = client();
        transport.enqueue(200, PAGE);
        transport.enqueue(200, LAST_PAGE);
        List<Object> ids = new ArrayList<>();
        pos.iterateTransactions("pa1", map("limit", 1, "provisional", true))
                .forEach(row -> ids.add(row.get("acquiringAccountId")));
        assertEquals(List.of("pa1", "pa2"), ids);
        assertEquals(POS + "/pa1/transactions?limit=1&cursor=c2&provisional=true", transport.apiCalls().get(1).url);
    }

    @Test
    void readsTheDayClosedWebhook() {
        BankPosDayClosed day = BankPosDayClosed.fromEvent(SignedWebhooks.verified("evt_day",
                BankPosEvents.DAY_CLOSED, "{\"acquiringAccountId\":\"pa1\",\"connectionId\":\"c1\","
                        + "\"merchantNumber\":\"000123\",\"businessDate\":\"2026-12-01\",\"saleCount\":12,"
                        + "\"saleAmountMinor\":\"150000\",\"refundCount\":1,\"refundAmountMinor\":\"5000\","
                        + "\"netAmountMinor\":\"-2500\",\"commissionAmountMinor\":\"2500\",\"currency\":\"TRY\","
                        + "\"extra\":\"dropped\"}"));
        assertEquals("evt_day", day.eventId());
        assertEquals("pa1", day.posAccountId());
        assertEquals("2026-12-01", day.businessDate());
        assertEquals(12L, day.saleCount());
        assertEquals("150000", day.saleAmountMinor());
        assertEquals("-2500", day.netAmountMinor());
        assertFalse(day.data().containsKey("extra"), "only allow-listed fields are kept");

        assertThrows(WebhookVerificationException.class, () -> BankPosDayClosed.fromEvent(SignedWebhooks.verified(
                "evt_tx", BankConnectEvents.TRANSACTION_RECEIVED, "{\"acquiringAccountId\":\"pa1\"}")));
        assertThrows(WebhookVerificationException.class, () -> BankPosDayClosed.fromEvent(SignedWebhooks.verified(
                "evt_bad", BankPosEvents.DAY_CLOSED, "{\"saleAmountMinor\":150000}")));
        assertEquals("bank_pos.*", BankPosEvents.PATTERN);
        assertEquals(List.of("bank_pos.day_closed"), BankPosEvents.ALL);
    }
}
