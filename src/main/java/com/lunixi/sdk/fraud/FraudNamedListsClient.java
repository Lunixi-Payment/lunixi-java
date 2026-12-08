package com.lunixi.sdk.fraud;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import com.lunixi.sdk.exception.ConfigurationException;
import com.lunixi.sdk.internal.ApiClient;
import com.lunixi.sdk.internal.RequestOptions;

/**
 * Named lists, referenced in rule values as {@code @list:<slug>}.
 *
 * <pre>
 * namedLists().list(includeArchived)               GET    /api/v1/fraud/named-lists
 * namedLists().create(list, actorId)               POST   /api/v1/fraud/named-lists
 * namedLists().update(listId, changes, actorId)    PATCH  /api/v1/fraud/named-lists/{id}
 * namedLists().archive(listId, actorId)            DELETE /api/v1/fraud/named-lists/{id}
 * namedLists().listItems(listId, limit, offset, search)  GET /api/v1/fraud/named-lists/{id}/items
 * namedLists().addItems(listId, items, actorId, dryRun)  POST /api/v1/fraud/named-lists/{id}/items
 * namedLists().removeItems(listId, values, itemIds, actorId)  POST /api/v1/fraud/named-lists/{id}/items/remove
 * </pre>
 *
 * <p>Needs the {@code fraud:manage_lists} permission. Writes need an {@code actorId} (sent as {@code X-Actor-Id},
 * written to the audit log). Changes reach decisions within seconds; flows do not need to be republished. Ready-made
 * lists ({@code scope: "platform"}, {@code readOnly: true}) can be read but not changed.
 */
public final class FraudNamedListsClient {

    private static final String ACTOR = "the person in your organization making the change";
    private static final Pattern SLUG = Pattern.compile(NamedListValues.SLUG_PATTERN);
    private static final Pattern UUID = Pattern.compile(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");

    private final ApiClient api;
    private final String path;

    FraudNamedListsClient(ApiClient api, String basePath) {
        this.api = api;
        this.path = basePath + "/named-lists";
    }

    /**
     * Your lists and the platform's ready-made lists.
     *
     * @param includeArchived also return archived lists
     * @return the list views
     */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> list(boolean includeArchived) {
        RequestOptions.Builder options = RequestOptions.builder();
        if (includeArchived) {
            options.query("includeArchived", "true");
        }
        Object lists = dataOf(api.request("GET", path, null, options.build())).get("lists");
        return lists instanceof List ? (List<Map<String, Object>>) lists : List.of();
    }

    /**
     * Creates a list ({@code slug}, {@code label}, {@code valueKind}, optional {@code description}). The slug and
     * value kind cannot be changed later.
     *
     * @param list    the list
     * @param actorId the person in your organization making the change
     * @return the list view
     * @throws ConfigurationException when the actor id or the body is invalid; nothing is sent
     */
    public Map<String, Object> create(Map<String, ?> list, String actorId) {
        String actor = UkClaimRequest.actorId(actorId, ACTOR);
        if (list == null) {
            throw new ConfigurationException("Named list must be an object.");
        }
        rejectUnknown(list, NamedListValues.CREATE_FIELDS, "named list");
        if (!(list.get("slug") instanceof String slug && SLUG.matcher(slug).matches())) {
            throw new ConfigurationException(
                    "slug must start with a lowercase letter and hold 2-64 lowercase letters, digits or underscores.");
        }
        if (!(list.get("label") instanceof String label && !label.isBlank())) {
            throw new ConfigurationException("label is required.");
        }
        text(list, "label", NamedListValues.MAX_LABEL_LENGTH, "label");
        if (!NamedListValues.VALUE_KINDS.contains(list.get("valueKind"))) {
            throw new ConfigurationException(
                    "valueKind must be one of: " + String.join(", ", NamedListValues.VALUE_KINDS) + ".");
        }
        text(list, "description", NamedListValues.MAX_DESCRIPTION_LENGTH, "description");
        return send("POST", path, list, actor);
    }

    /**
     * Changes the {@code label} and/or {@code description} of a list.
     *
     * @param listId  the list's id
     * @param changes the fields to change
     * @param actorId the person in your organization making the change
     * @return the list view
     */
    public Map<String, Object> update(String listId, Map<String, ?> changes, String actorId) {
        String target = listPath(listId);
        String actor = UkClaimRequest.actorId(actorId, ACTOR);
        if (changes == null || changes.isEmpty()) {
            throw new ConfigurationException("Pass label and/or description to change.");
        }
        rejectUnknown(changes, NamedListValues.UPDATE_FIELDS, "named list update");
        text(changes, "label", NamedListValues.MAX_LABEL_LENGTH, "label");
        text(changes, "description", NamedListValues.MAX_DESCRIPTION_LENGTH, "description");
        return send("PATCH", target, changes, actor);
    }

    /**
     * Archives a list. A list used by a flow or rule group that is not archived is refused with 409
     * {@code fraud.named_list.in_use} ({@code details.usage}).
     *
     * @param listId  the list's id
     * @param actorId the person in your organization making the change
     * @return the list view
     */
    public Map<String, Object> archive(String listId, String actorId) {
        String target = listPath(listId);
        String actor = UkClaimRequest.actorId(actorId, ACTOR);
        return send("DELETE", target, null, actor);
    }

    /**
     * One page of a list's values: {@code list}, {@code items}, {@code total}, {@code limit}, {@code offset}.
     * Personal data kinds are returned masked; {@code search} matches an exact value.
     *
     * @param listId the list's id
     * @param limit  page size 1–500, or {@code null} for the default (50)
     * @param offset values to skip, or {@code null}
     * @param search an exact value to look up, or {@code null}
     * @return the page
     */
    public Map<String, Object> listItems(String listId, Integer limit, Integer offset, String search) {
        String target = listPath(listId) + "/items";
        RequestOptions.Builder options = RequestOptions.builder();
        if (limit != null) {
            if (limit < 1 || limit > NamedListValues.MAX_PAGE_SIZE) {
                throw new ConfigurationException(
                        "limit must be an integer from 1 to " + NamedListValues.MAX_PAGE_SIZE + ".");
            }
            options.query("limit", limit);
        }
        if (offset != null) {
            if (offset < 0) {
                throw new ConfigurationException("offset must be a non-negative integer.");
            }
            options.query("offset", offset);
        }
        if (search != null && !search.isEmpty()) {
            if (search.length() > NamedListValues.MAX_VALUE_LENGTH) {
                throw new ConfigurationException(
                        "search must be a string of at most " + NamedListValues.MAX_VALUE_LENGTH + " characters.");
            }
            options.query("search", search);
        }
        return dataOf(api.request("GET", target, null, options.build()));
    }

    /**
     * Adds up to 5,000 values ({@code value}, optional {@code note} and {@code expiresAt}). Values already on the list
     * are reported, not rewritten. Every row comes back with a {@code verdict} ({@link NamedListValues#ITEM_VERDICTS})
     * and, when invalid, a {@code reason} ({@link NamedListValues#ITEM_REASONS}).
     *
     * @param listId  the list's id
     * @param items   the values
     * @param actorId the person in your organization making the change
     * @param dryRun  {@code true} to report row by row without writing; {@code null} to omit
     * @return the per-row result
     */
    public Map<String, Object> addItems(String listId, List<? extends Map<String, ?>> items, String actorId,
            Boolean dryRun) {
        String target = listPath(listId) + "/items";
        String actor = UkClaimRequest.actorId(actorId, ACTOR);
        List<? extends Map<String, ?>> rows = items == null ? List.of() : items;
        callSize(rows.size(), "items");
        for (int index = 0; index < rows.size(); index++) {
            item(rows.get(index), "items[" + index + "]");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("items", rows);
        if (dryRun != null) {
            body.put("dryRun", dryRun);
        }
        return send("POST", target, body, actor);
    }

    /**
     * Removes values by value and/or by item id (up to 5,000 together). Returns {@code removed}, {@code notFound},
     * {@code invalid}, {@code listVersion}, {@code itemCount}.
     *
     * @param listId  the list's id
     * @param values  values to remove, or {@code null}
     * @param itemIds item ids to remove, or {@code null}
     * @param actorId the person in your organization making the change
     * @return the counts
     */
    public Map<String, Object> removeItems(String listId, List<String> values, List<String> itemIds, String actorId) {
        String target = listPath(listId) + "/items/remove";
        String actor = UkClaimRequest.actorId(actorId, ACTOR);
        List<String> valueList = values == null ? List.of() : values;
        List<String> idList = itemIds == null ? List.of() : itemIds;
        callSize(valueList.size() + idList.size(), "values and itemIds together");
        List<String> all = new ArrayList<>(valueList);
        all.addAll(idList);
        if (all.stream().anyMatch(entry -> entry == null || entry.isEmpty())) {
            throw new ConfigurationException("values and itemIds must be non-empty strings.");
        }
        if (idList.stream().anyMatch(id -> !UUID.matcher(id).matches())) {
            throw new ConfigurationException("itemIds must hold item UUIDs.");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        if (!valueList.isEmpty()) {
            body.put("values", valueList);
        }
        if (!idList.isEmpty()) {
            body.put("itemIds", idList);
        }
        return send("POST", target, body, actor);
    }

    private Map<String, Object> send(String method, String target, Object body, String actor) {
        return dataOf(api.request(method, target, body, RequestOptions.builder().actorId(actor).build()));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> dataOf(Map<String, Object> response) {
        if (response == null) {
            return Map.of();
        }
        return response.get("data") instanceof Map<?, ?> data ? (Map<String, Object>) data : response;
    }

    private String listPath(String listId) {
        if (listId == null || !UUID.matcher(listId).matches()) {
            throw new ConfigurationException("listId must be the list's UUID.");
        }
        return path + "/" + URLEncoder.encode(listId, StandardCharsets.UTF_8);
    }

    private static void item(Map<String, ?> item, String where) {
        if (item == null) {
            throw new ConfigurationException(where + " must be an object.");
        }
        rejectUnknown(item, NamedListValues.ITEM_FIELDS, where);
        if (!(item.get("value") instanceof String value && !value.isEmpty()
                && value.length() <= NamedListValues.MAX_VALUE_LENGTH)) {
            throw new ConfigurationException(where + ".value must be a non-empty string of at most "
                    + NamedListValues.MAX_VALUE_LENGTH + " characters.");
        }
        text(item, "note", NamedListValues.MAX_NOTE_LENGTH, where + ".note");
        if (item.containsKey("expiresAt") && !isIso(item.get("expiresAt"))) {
            throw new ConfigurationException(where + ".expiresAt must be an ISO 8601 date-time string.");
        }
    }

    private static boolean isIso(Object value) {
        if (!(value instanceof String text)) {
            return false;
        }
        try {
            OffsetDateTime.parse(text);
            return true;
        } catch (DateTimeParseException notDateTime) {
            try {
                LocalDate.parse(text);
                return true;
            } catch (DateTimeParseException notDate) {
                return false;
            }
        }
    }

    private static void callSize(int count, String what) {
        if (count < 1 || count > NamedListValues.MAX_ITEMS_PER_CALL) {
            throw new ConfigurationException(
                    what + " must hold 1 to " + NamedListValues.MAX_ITEMS_PER_CALL + " entries per call.");
        }
    }

    private static void rejectUnknown(Map<String, ?> object, List<String> allowed, String where) {
        for (String key : object.keySet()) {
            if (!allowed.contains(key)) {
                throw new ConfigurationException(
                        "Unknown " + where + " field \"" + key + "\"; the gateway rejects it with 400.");
            }
        }
    }

    private static void text(Map<String, ?> object, String key, int max, String field) {
        if (object.containsKey(key) && !(object.get(key) instanceof String text && text.length() <= max)) {
            throw new ConfigurationException(field + " must be a string of at most " + max + " characters.");
        }
    }
}
