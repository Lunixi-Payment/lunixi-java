package com.lunixi.sdk.bankconnect;

import static com.lunixi.sdk.bankconnect.BankConnectClientTest.BASE;
import static com.lunixi.sdk.bankconnect.BankConnectClientTest.GATEWAY;
import static com.lunixi.sdk.bankconnect.BankConnectClientTest.assertSigned;
import static com.lunixi.sdk.bankconnect.BankConnectClientTest.map;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.lunixi.sdk.LunixiClient;
import com.lunixi.sdk.LunixiConfig;
import com.lunixi.sdk.auth.Ed25519KeyPair;
import com.lunixi.sdk.exception.ConfigurationException;
import com.lunixi.sdk.json.Json;
import com.lunixi.sdk.support.RecordingTransport;

/** Route preview, the receiver variants of a transfer and the saved recipients (bodies, paths, checks). */
class BankTransferRecipientClientTest {

    static final String IBAN = "TR330006100519786457841326";
    static final String TRANSFER = "{\"status\":\"success\",\"data\":{\"transfer\":{\"id\":\"t1\",\"plannedRail\":"
            + "\"FAST\",\"railFallbackFrom\":null,\"recipientId\":\"r1\",\"receiverAccountId\":null},"
            + "\"stepUp\":null,\"replayed\":false}}";
    static final String RECIPIENT = "{\"status\":\"success\",\"data\":{\"recipientId\":\"r1\",\"ibanMasked\":"
            + "\"TR33 **** 1326\",\"name\":\"Ayse Yilmaz\",\"nickname\":null,\"useCount\":0}}";

    RecordingTransport transport = new RecordingTransport("/api/v1/auth/token", "fixture-only");

    BankConnectClient client() {
        return LunixiClient.create(LunixiConfig.builder().baseUrl(GATEWAY).keyId("test-key")
                .privateKey(Ed25519KeyPair.generate().privateKeyPem()).transport(transport).maxRetries(0)
                .build()).bankConnect();
    }

    void assertNothingSent() {
        assertTrue(transport.apiCalls().isEmpty(), "no request may be sent");
    }

    // ── Preview ───────────────────────────────────────────────────────────────────────────────────────────────

    @Test
    void previewSendsOneReceiverWithoutAKey() {
        BankConnectClient bank = client();
        transport.enqueue(200, "{\"status\":\"success\",\"data\":{\"rail\":\"FAST\",\"arrival\":\"INSTANT\","
                + "\"receiverBank\":{\"code\":\"0046\",\"name\":\"Akbank\",\"logoUrl\":null},\"ownAccount\":null,"
                + "\"fastStatus\":\"ACTIVE\",\"notes\":[\"fast_limit_exceeded\"]}}");
        Map<String, Object> preview = bank.transfers().preview(map("accountId", " acc_1 ", "amountMinor", "150075",
                "receiverIban", " " + IBAN + " ", "currency", "try"));
        assertEquals(BankConnectValues.TransferRail.FAST, preview.get("rail"));
        assertEquals(BankConnectValues.TransferArrival.INSTANT, preview.get("arrival"));
        assertEquals(BankConnectValues.FastStatus.ACTIVE, preview.get("fastStatus"));
        assertEquals(List.of(BankConnectValues.TransferPreviewNote.FAST_LIMIT_EXCEEDED), preview.get("notes"));
        RecordingTransport.Call call = transport.onlyApiCall();
        assertEquals("POST", call.method);
        assertEquals(BASE + "/transfers/preview", call.url);
        assertNull(call.headers.get("Idempotency-Key"), "a preview takes no key");
        assertSigned(call);
        assertEquals(map("accountId", "acc_1", "amountMinor", "150075", "receiverIban", IBAN, "currency", "TRY"),
                Json.parseObject(call.body));
    }

    @Test
    void previewNeedsExactlyOneReceiver() {
        BankConnectClient bank = client();
        List<Map<String, Object>> bad = new ArrayList<>();
        bad.add(map("accountId", "acc_1", "amountMinor", "100"));
        bad.add(map("accountId", "acc_1", "amountMinor", "100", "receiverIban", IBAN, "recipientId", "r1"));
        bad.add(map("accountId", "acc_1", "amountMinor", "100", "recipientId", "r1", "receiverAccountId", "acc_2"));
        bad.add(map("accountId", "acc_1", "amountMinor", "100", "recipientId", " "));
        bad.add(map("accountId", "acc_1", "amountMinor", "100", "receiverIban", "TR" + "0".repeat(41)));
        bad.add(map("accountId", "acc_1", "amountMinor", "0", "recipientId", "r1"));
        bad.add(map("accountId", "acc_1", "amountMinor", "100", "recipientId", "r1", "receiverName", "Ayse"));
        bad.add(map("accountId", "acc_1", "amountMinor", "100", "recipientId", "r1", "currency", "TL"));
        for (Map<String, Object> body : bad) {
            assertThrows(ConfigurationException.class, () -> bank.transfers().preview(body), body.toString());
        }
        assertNothingSent();
    }

    // ── Create with a saved recipient or an own account ───────────────────────────────────────────────────────

    @Test
    void createWithASavedRecipientNeedsNoName() {
        BankConnectClient bank = client();
        transport.enqueue(201, TRANSFER);
        Map<String, Object> created = bank.transfers().create(map("accountId", "acc_1", "recipientId", " r1 ",
                "amountMinor", "2500", "saveRecipient", map("nickname", " Rent ")), "payout-2026-0002");
        @SuppressWarnings("unchecked")
        Map<String, Object> transfer = (Map<String, Object>) created.get("transfer");
        assertEquals("FAST", transfer.get("plannedRail"));
        assertEquals("r1", transfer.get("recipientId"));
        RecordingTransport.Call call = transport.onlyApiCall();
        assertEquals(BASE + "/transfers", call.url);
        assertEquals("payout-2026-0002", call.headers.get("Idempotency-Key"));
        assertEquals(map("accountId", "acc_1", "recipientId", "r1", "amountMinor", "2500", "saveRecipient",
                map("nickname", "Rent")), Json.parseObject(call.body));
    }

    @Test
    void createToAnOwnAccountAndAnEmptySaveRecipient() {
        BankConnectClient bank = client();
        transport.enqueue(201, TRANSFER);
        transport.enqueue(201, TRANSFER);
        bank.transfers().create(map("accountId", "acc_1", "receiverAccountId", "acc_2", "amountMinor", "100"));
        bank.transfers().create(map("accountId", "acc_1", "receiverIban", IBAN, "receiverName", " Ayse Yilmaz ",
                "amountMinor", "100", "saveRecipient", map("nickname", "")));
        List<RecordingTransport.Call> calls = transport.apiCalls();
        assertEquals(map("accountId", "acc_1", "receiverAccountId", "acc_2", "amountMinor", "100"),
                Json.parseObject(calls.get(0).body));
        assertEquals(map("accountId", "acc_1", "receiverIban", IBAN, "receiverName", "Ayse Yilmaz", "amountMinor",
                "100", "saveRecipient", map()), Json.parseObject(calls.get(1).body));
        assertNotNull(calls.get(0).headers.get("Idempotency-Key"));
    }

    @Test
    void createReceiverRulesFailBeforeSending() {
        BankConnectClient bank = client();
        List<Map<String, Object>> bad = new ArrayList<>();
        bad.add(map("accountId", "acc_1", "amountMinor", "100", "receiverIban", IBAN));
        bad.add(map("accountId", "acc_1", "amountMinor", "100", "receiverName", "Ayse Yilmaz"));
        bad.add(map("accountId", "acc_1", "amountMinor", "100", "receiverIban", IBAN, "receiverName", "Ayse Yilmaz",
                "receiverAccountId", "acc_2"));
        bad.add(map("accountId", "acc_1", "amountMinor", "100", "recipientId", "r1", "receiverName", "A"));
        bad.add(map("accountId", "acc_1", "amountMinor", "100", "recipientId", "r1", "saveRecipient", "yes"));
        bad.add(map("accountId", "acc_1", "amountMinor", "100", "recipientId", "r1", "saveRecipient",
                map("name", "Rent")));
        bad.add(map("accountId", "acc_1", "amountMinor", "100", "recipientId", "r1", "saveRecipient",
                map("nickname", "x".repeat(65))));
        for (Map<String, Object> body : bad) {
            assertThrows(ConfigurationException.class, () -> bank.transfers().create(body), body.toString());
        }
        assertNothingSent();
    }

    // ── Saved recipients ──────────────────────────────────────────────────────────────────────────────────────

    @Test
    void recipientCrudUsesTheRoutes() {
        BankConnectClient bank = client();
        transport.enqueue(200, "{\"status\":\"success\",\"data\":{\"items\":[{\"recipientId\":\"r1\"}]},"
                + "\"pageInfo\":{\"hasMore\":false,\"nextCursor\":null}}");
        transport.enqueue(201, RECIPIENT);
        transport.enqueue(200, RECIPIENT);
        transport.enqueue(200, "{\"status\":\"success\",\"data\":{\"deleted\":true}}");
        BankConnectPage page = bank.transferRecipients().list(map("q", " ayse ", "limit", 20));
        assertEquals("r1", page.items().get(0).get("recipientId"));
        assertEquals("r1", bank.transferRecipients().create(map("iban", " " + IBAN + " ", "name", "Ayse Yilmaz",
                "nickname", " Landlord ")).get("recipientId"));
        bank.transferRecipients().update("r 1", map("nickname", ""));
        assertEquals(Boolean.TRUE, bank.transferRecipients().delete("r1").get("deleted"));
        List<RecordingTransport.Call> calls = transport.apiCalls();
        assertEquals("GET", calls.get(0).method);
        assertEquals(BASE + "/transfer-recipients?limit=20&q=ayse", calls.get(0).url);
        assertEquals("POST", calls.get(1).method);
        assertEquals(BASE + "/transfer-recipients", calls.get(1).url);
        assertEquals(map("iban", IBAN, "name", "Ayse Yilmaz", "nickname", "Landlord"),
                Json.parseObject(calls.get(1).body));
        assertEquals("PATCH", calls.get(2).method);
        assertEquals(BASE + "/transfer-recipients/r%201", calls.get(2).url);
        assertEquals(map("nickname", ""), Json.parseObject(calls.get(2).body), "an empty nickname removes it");
        assertEquals("DELETE", calls.get(3).method);
        assertEquals(BASE + "/transfer-recipients/r1", calls.get(3).url);
        assertNull(calls.get(3).body);
        for (RecordingTransport.Call call : calls) {
            assertSigned(call);
            assertNull(call.headers.get("Idempotency-Key"));
        }
    }

    @Test
    void recipientBodiesAreCheckedBeforeSending() {
        BankConnectClient bank = client();
        BankTransferRecipientClient recipients = bank.transferRecipients();
        assertThrows(ConfigurationException.class, () -> recipients.create(map("iban", IBAN)));
        assertThrows(ConfigurationException.class, () -> recipients.create(map("iban", IBAN, "name", "A")));
        assertThrows(ConfigurationException.class, () -> recipients.create(map("iban", IBAN, "name", "Ayse",
                "nickname", "x".repeat(65))));
        assertThrows(ConfigurationException.class, () -> recipients.create(map("iban", IBAN, "name", "Ayse",
                "bankCode", "0046")));
        assertThrows(ConfigurationException.class, () -> recipients.update("r1", map()));
        assertThrows(ConfigurationException.class, () -> recipients.update("r1", map("iban", IBAN)));
        assertThrows(ConfigurationException.class, () -> recipients.update("r1", map("name", " ")));
        assertThrows(ConfigurationException.class, () -> recipients.update(" ", map("name", "Ayse")));
        assertThrows(ConfigurationException.class, () -> recipients.delete(null));
        assertThrows(ConfigurationException.class, () -> recipients.list(map("q", " ")));
        assertThrows(ConfigurationException.class, () -> recipients.list(map("q", "x".repeat(65))));
        assertThrows(ConfigurationException.class, () -> recipients.list(map("status", "ACTIVE")));
        assertNothingSent();
    }
}
