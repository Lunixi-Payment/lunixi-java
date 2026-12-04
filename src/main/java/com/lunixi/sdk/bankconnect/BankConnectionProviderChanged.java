package com.lunixi.sdk.bankconnect;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.lunixi.sdk.internal.WebhookPayloads;
import com.lunixi.sdk.webhook.WebhookEvent;

/**
 * The {@code data} of a verified {@link BankConnectionEvents#PROVIDER_CHANGED} webhook: a connection was moved to
 * another provider of the same bank. The previous connection is {@code DISCONNECTED}
 * ({@link BankConnectValues.ConnectionStatusReason#PROVIDER_MIGRATED}); replace its connection and account ids with
 * the new ones from {@link #accountLinks()}. Only the allow-listed fields ({@link #FIELDS}) are kept; a field without
 * a value is {@code null}. Sent once per move; dedupe on the event id.
 */
public final class BankConnectionProviderChanged {

    /** The fields the gateway delivers; no other key is sent. */
    public static final List<String> FIELDS = List.of("previousConnectionId", "connectionId", "bankEftCode",
            "bankName", "previousProviderCode", "providerCode", "providerDisplayName", "status", "accountLinks",
            "changedAt");

    /**
     * One account of a provider change ({@code accountLinks[]}).
     *
     * @param fromAccountId the account id on the previous connection
     * @param toAccountId   the same account's id on the new connection
     * @param matchedBy     how the two were matched: a {@link BankConnectValues.AccountLinkMatchedBy} value
     */
    public record AccountLink(String fromAccountId, String toAccountId, String matchedBy) {
    }

    private final String eventId;
    private final Map<String, Object> data;

    private BankConnectionProviderChanged(String eventId, Map<String, Object> data) {
        this.eventId = eventId;
        this.data = data;
    }

    /**
     * @param event a webhook verified with {@link com.lunixi.sdk.webhook.WebhookVerifier}
     * @return the provider change
     * @throws com.lunixi.sdk.exception.WebhookVerificationException when it is another event type
     */
    public static BankConnectionProviderChanged fromEvent(WebhookEvent event) {
        Map<String, Object> data = WebhookPayloads.read(event, BankConnectionEvents.ALL, FIELDS, List.of(),
                "a bank connection");
        return new BankConnectionProviderChanged(event.id(), data);
    }

    /** @return the event id */
    public String eventId() {
        return eventId;
    }

    /** @return the connection that was replaced */
    public String previousConnectionId() {
        return string("previousConnectionId");
    }

    /** @return the new connection */
    public String connectionId() {
        return string("connectionId");
    }

    /** @return the bank's EFT code */
    public String bankEftCode() {
        return string("bankEftCode");
    }

    /** @return the bank's name */
    public String bankName() {
        return string("bankName");
    }

    /** @return the previous connection's provider code */
    public String previousProviderCode() {
        return string("previousProviderCode");
    }

    /** @return the new connection's provider code */
    public String providerCode() {
        return string("providerCode");
    }

    /** @return the new provider's display name */
    public String providerDisplayName() {
        return string("providerDisplayName");
    }

    /** @return the new connection's {@link BankConnectValues.ConnectionStatus} value ({@code ACTIVE}, {@code PENDING_SETUP}) */
    public String status() {
        return string("status");
    }

    /** @return each previous account and its id on the new connection; empty when no account was carried over */
    public List<AccountLink> accountLinks() {
        List<AccountLink> links = new ArrayList<>();
        if (data.get("accountLinks") instanceof List<?> rows) {
            for (Object row : rows) {
                if (row instanceof Map<?, ?> link) {
                    links.add(new AccountLink(text(link.get("fromAccountId")), text(link.get("toAccountId")),
                            text(link.get("matchedBy"))));
                }
            }
        }
        return List.copyOf(links);
    }

    /** @return when the provider was changed (ISO 8601) */
    public String changedAt() {
        return string("changedAt");
    }

    /** @return the allow-listed {@code data} */
    public Map<String, Object> data() {
        return data;
    }

    private String string(String field) {
        return WebhookPayloads.string(data, field).orElse(null);
    }

    private static String text(Object value) {
        return value instanceof String text ? text : null;
    }
}
