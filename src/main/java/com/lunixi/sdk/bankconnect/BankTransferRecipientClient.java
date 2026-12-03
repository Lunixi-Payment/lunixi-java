package com.lunixi.sdk.bankconnect;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.lunixi.sdk.exception.ConfigurationException;
import com.lunixi.sdk.http.Envelope;
import com.lunixi.sdk.internal.ApiClient;
import com.lunixi.sdk.internal.Checks;
import com.lunixi.sdk.internal.CursorPages;

/**
 * Saved transfer recipients ({@code /api/v1/bank-connect/transfer-recipients}),
 * {@code client.bankConnect().transferRecipients()}.
 *
 * <p>Same scope ({@code bank-connect:transfer}) and IP allowlist rule as {@link BankTransferClient}; every route is
 * signed. The full IBAN is never returned (only {@code ibanMasked}); send money to a saved recipient with
 * {@code transfers().create(Map.of("recipientId", …, …))}. One recipient per IBAN and environment: adding an IBAN
 * that is already saved is 409 {@code bank_connect.transfer.recipient_exists} ({@code details.recipientId}).
 *
 * <p>A recipient is {@code {recipientId, environment, ibanMasked, name, nickname, bankCode, bankName, bankLogoUrl,
 * lastUsedAt, useCount, createdAt, updatedAt}}. Bodies and filters are checked against {@link BankTransferRoutes}
 * before sending.
 */
public final class BankTransferRecipientClient {

    private static final List<String> UPDATE_FIELDS = List.of("name", "nickname");

    private final ApiClient api;

    BankTransferRecipientClient(ApiClient api) {
        this.api = api;
    }

    /** @return the first page of saved recipients */
    public BankConnectPage list() {
        return list(Map.of());
    }

    /**
     * Saved recipients, newest first ({@code GET /transfer-recipients}). Filters: {@code q} (1–64 characters; name,
     * nickname or bank name), {@code limit} 1–100, {@code cursor}.
     */
    public BankConnectPage list(Map<String, ?> filters) {
        return new BankConnectPage(BankTransferClient.invoke(api, "listTransferRecipients", Map.of(),
                BankTransferClient.query(filters, "listTransferRecipients"), null, null));
    }

    /** Every saved recipient matching the filters, following the cursors. */
    public Iterable<Map<String, Object>> iterate(Map<String, ?> filters) {
        return CursorPages.iterate(filters, this::list, BankConnectPage::items, BankConnectPage::continuation);
    }

    /**
     * Adds a recipient ({@code POST /transfer-recipients}, HTTP 201).
     *
     * @param request {@code iban} (TR IBAN), {@code name} (2–140 characters), optional {@code nickname} (at most 64
     *                characters)
     * @return the saved recipient
     */
    public Map<String, Object> create(Map<String, ?> request) {
        Map<String, Object> body = BankTransferClient.checkBody("createTransferRecipient", request);
        body.put("name", BankTransferClient.checkName("name", body.get("name")));
        if (body.containsKey("nickname")) {
            body.put("nickname", BankTransferClient.checkNickname(body.get("nickname")));
        }
        return Envelope.data(BankTransferClient.invoke(api, "createTransferRecipient", Map.of(), null, body, null));
    }

    /**
     * Changes {@code name} and/or {@code nickname} ({@code PATCH /transfer-recipients/{recipientId}}); the IBAN
     * cannot change. {@code nickname} {@code ""} removes the nickname (sent as is).
     *
     * @param recipientId the recipient id
     * @param changes     {@code name} (2–140 characters) and/or {@code nickname} (at most 64 characters)
     * @return the updated recipient
     */
    public Map<String, Object> update(String recipientId, Map<String, ?> changes) {
        Map<String, Object> given = Checks.plainMap(changes, "updateTransferRecipient changes");
        List<String> unknown = new ArrayList<>();
        for (String key : given.keySet()) {
            if (!UPDATE_FIELDS.contains(key)) {
                unknown.add(key);
            }
        }
        if (!unknown.isEmpty()) {
            throw new ConfigurationException("updateTransferRecipient does not accept " + String.join(", ", unknown)
                    + ".");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        if (given.containsKey("name")) {
            body.put("name", BankTransferClient.checkName("name", given.get("name")));
        }
        if (given.containsKey("nickname")) {
            body.put("nickname", BankTransferClient.checkNickname(given.get("nickname")));
        }
        if (body.isEmpty()) {
            throw new ConfigurationException("updateTransferRecipient needs name or nickname.");
        }
        return Envelope.data(BankTransferClient.invoke(api, "updateTransferRecipient",
                Map.of("recipientId", Checks.text(recipientId, "recipientId")), null, body, null));
    }

    /**
     * Removes a recipient ({@code DELETE /transfer-recipients/{recipientId}}); past transfers are not affected and
     * the IBAN can be added again.
     *
     * @param recipientId the recipient id
     * @return {@code {deleted: true}}
     */
    public Map<String, Object> delete(String recipientId) {
        return Envelope.data(BankTransferClient.invoke(api, "deleteTransferRecipient",
                Map.of("recipientId", Checks.text(recipientId, "recipientId")), null, null, null));
    }
}
