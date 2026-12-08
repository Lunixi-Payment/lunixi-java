package com.lunixi.sdk.fraud;

import java.util.List;

/**
 * Named lists — wire values of {@code /api/v1/fraud/named-lists} ({@link FraudNamedListsClient}).
 *
 * <p>A list is referenced in a rule value as {@code @list:<slug>} and resolved at decision time. The same lists as
 * the Node SDK's {@code named-list-values.js}.
 */
public final class NamedListValues {

    /** Kinds of values a list holds ({@code valueKind}); it cannot be changed later. */
    public static final List<String> VALUE_KINDS = List.of(
            "country", "currency", "mcc", "bin", "ip", "asn", "customer_id", "terminal_id", "text", "email", "phone",
            "tc_number", "card_fingerprint");

    /** Kinds stored only as a keyed digest plus a mask; their values are returned masked. */
    public static final List<String> PERSONAL_DATA_KINDS = List.of("email", "phone", "tc_number", "card_fingerprint");

    /** Per-row result of {@link FraudNamedListsClient#addItems} ({@code rows[].verdict}). */
    public static final List<String> ITEM_VERDICTS = List.of("new", "duplicate_in_request", "already_listed", "invalid");

    /** {@code reason} of an {@code invalid} row. */
    public static final List<String> ITEM_REASONS = List.of("invalid_value", "note_too_long", "invalid_expires_at");

    /** {@code scope} values; platform lists are read-only. */
    public static final List<String> SCOPES = List.of("platform", "merchant");

    /** {@code status} values. */
    public static final List<String> STATUSES = List.of("ACTIVE", "ARCHIVED");

    /** Fields of a create body. */
    public static final List<String> CREATE_FIELDS = List.of("slug", "label", "valueKind", "description");

    /** Fields of an update body. */
    public static final List<String> UPDATE_FIELDS = List.of("label", "description");

    /** Fields of one added value. */
    public static final List<String> ITEM_FIELDS = List.of("value", "note", "expiresAt");

    /** Fields of a remove body. */
    public static final List<String> REMOVE_FIELDS = List.of("values", "itemIds");

    /** Precedes the slug in a rule value. */
    public static final String REFERENCE_PREFIX = "@list:";

    /** Reference name: a lowercase letter, then 1–63 lowercase letters, digits or underscores. */
    public static final String SLUG_PATTERN = "^[a-z][a-z0-9_]{1,63}$";

    /** Active lists per merchant. */
    public static final int MAX_LISTS_PER_MERCHANT = 200;
    /** Values per list. */
    public static final int MAX_ITEMS_PER_LIST = 100_000;
    /** Values added or removed in one call. */
    public static final int MAX_ITEMS_PER_CALL = 5_000;
    /** Longest label. */
    public static final int MAX_LABEL_LENGTH = 120;
    /** Longest description. */
    public static final int MAX_DESCRIPTION_LENGTH = 500;
    /** Longest note of a value. */
    public static final int MAX_NOTE_LENGTH = 200;
    /** Longest value. */
    public static final int MAX_VALUE_LENGTH = 256;
    /** Largest page of {@link FraudNamedListsClient#listItems}. */
    public static final int MAX_PAGE_SIZE = 500;

    private NamedListValues() {
    }
}
