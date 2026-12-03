package com.lunixi.sdk.payment;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import com.lunixi.sdk.exception.ConfigurationException;

/**
 * The {@code routing} object: pins a payment to a provider and/or one of your connections on direct payments,
 * checkout and marketplace intents, marketplace card charges, split payment legs, payment link creation,
 * subscription creation and the installment quote.
 *
 * <pre>{@code
 * RoutingPin pin = RoutingPin.credential(credentialId).withMode(RoutingPinMode.STRICT);
 * DirectMethodPaymentRequest.create("10000", "TRY", "order-1").withCard(card).withRouting(pin);
 * }</pre>
 *
 * <p>At least one of {@code providerCode} and {@code credentialId} is required; {@code credentialId} is a
 * connection id from {@link PaymentConnectionsClient#list()} or the panel and does not change, so keep it in your
 * configuration. Whether the connection is yours and belongs to the provider is checked by the gateway.
 */
public final class RoutingPin {

    /** Fields of the {@code routing} request object. */
    public static final List<String> FIELDS = List.of("providerCode", "credentialId", "mode");
    /** Fields of the {@code routing} result of a pinned payment. */
    public static final List<String> RESULT_FIELDS = List.of("requested", "outcome", "reason");

    private static final Pattern CREDENTIAL_ID = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    private final String providerCode;
    private final String credentialId;
    private final String mode;

    private RoutingPin(String providerCode, String credentialId, String mode) {
        this.providerCode = providerCode;
        this.credentialId = credentialId;
        this.mode = mode;
        toMap();
    }

    /**
     * A pin to a provider ({@code providerCode} from {@link PaymentsClient#listPaymentMethods()}).
     *
     * @param providerCode the provider code
     * @return the pin
     */
    public static RoutingPin provider(String providerCode) { return new RoutingPin(providerCode, null, null); }

    /**
     * A pin to one of your connections ({@code credentialId} from {@link PaymentConnectionsClient#list()}).
     *
     * @param credentialId the connection id (uuid)
     * @return the pin
     */
    public static RoutingPin credential(String credentialId) { return new RoutingPin(null, credentialId, null); }

    /**
     * Adds or replaces the provider code (both given: the connection must be the provider's).
     *
     * @param value the provider code
     * @return a new pin
     */
    public RoutingPin withProviderCode(String value) { return new RoutingPin(value, credentialId, mode); }

    /**
     * Adds or replaces the connection id.
     *
     * @param value the connection id (uuid)
     * @return a new pin
     */
    public RoutingPin withCredentialId(String value) { return new RoutingPin(providerCode, value, mode); }

    /**
     * Sets {@link RoutingPinMode#PREFER} (the gateway's default when left out) or {@link RoutingPinMode#STRICT}.
     *
     * @param value the mode
     * @return a new pin
     */
    public RoutingPin withMode(String value) { return new RoutingPin(providerCode, credentialId, value); }

    /** @return the provider code, or {@code null} */
    public String providerCode() { return providerCode; }

    /** @return the connection id, or {@code null} */
    public String credentialId() { return credentialId; }

    /** @return the mode, or {@code null} (the gateway's default {@code PREFER}) */
    public String mode() { return mode; }

    /**
     * The wire object with the given fields only.
     *
     * @return a new map
     * @throws ConfigurationException when the pin is not valid
     */
    public Map<String, Object> toMap() {
        Map<String, Object> raw = new LinkedHashMap<>();
        if (providerCode != null) { raw.put("providerCode", providerCode); }
        if (credentialId != null) { raw.put("credentialId", credentialId); }
        if (mode != null) { raw.put("mode", mode); }
        return require(raw, "routing");
    }

    /**
     * Checks a {@code routing} value (a {@link RoutingPin} or a map) and returns the wire object.
     *
     * @param value the value
     * @param path  the field path for the error message
     * @return a new map with the given fields only
     * @throws ConfigurationException when the value is not a valid pin
     */
    public static Map<String, Object> require(Object value, String path) {
        if (value instanceof RoutingPin pin) { return pin.toMap(); }
        if (!(value instanceof Map<?, ?> map)) {
            throw new ConfigurationException(path + " must be an object such as {credentialId, mode: STRICT}.");
        }
        List<String> unknown = new ArrayList<>();
        for (Object key : map.keySet()) {
            if (key == null || !FIELDS.contains(key)) { unknown.add(String.valueOf(key)); }
        }
        if (!unknown.isEmpty()) {
            throw new ConfigurationException("Unknown " + path + " field(s): " + String.join(", ", unknown) + "; "
                    + path + " takes " + String.join(", ", FIELDS) + ".");
        }
        Map<String, Object> pin = new LinkedHashMap<>();
        if (map.get("providerCode") != null) { pin.put("providerCode", PaymentRules.requireProviderCode(map.get("providerCode"))); }
        Object credential = map.get("credentialId");
        if (credential != null) {
            if (!(credential instanceof String text) || !CREDENTIAL_ID.matcher(text).matches()) {
                throw new ConfigurationException(path + ".credentialId must be a connection id (uuid) from "
                        + "payments().connections().list().");
            }
            pin.put("credentialId", text);
        }
        if (pin.isEmpty()) { throw new ConfigurationException(path + " needs providerCode, credentialId or both."); }
        Object mode = map.get("mode");
        if (mode != null) {
            if (!RoutingPinMode.ALL.contains(mode)) {
                throw new ConfigurationException(path + ".mode must be PREFER or STRICT; got " + PaymentMethod.quote(mode) + ".");
            }
            pin.put("mode", mode);
        }
        return pin;
    }

    /**
     * Checks {@code body.routing} of a raw body when present and returns the body with the checked copy. With a
     * method block that names a {@code providerCode} both codes must be equal (otherwise the gateway answers 400
     * {@code payment.routing.pin_mismatch}); {@code BANK_TRANSFER} takes no {@code routing}. In a body map the value is
     * the wire map ({@link #toMap()}), not a {@link RoutingPin}.
     *
     * @param body              the body
     * @param path              the field path for the error message
     * @param paymentMethod     the body's payment method, or {@code null}
     * @param blockProviderCode the {@code providerCode} of a non-card method block, or {@code null}
     * @throws ConfigurationException when the pin breaks a rule
     */
    public static void assertField(Map<?, ?> body, String path, String paymentMethod, Object blockProviderCode) {
        if (body == null || !body.containsKey("routing")) { return; }
        if (body.get("routing") == null) { throw new ConfigurationException(path + " must be an object; leave it out for no pin."); }
        if (body.get("routing") instanceof RoutingPin) {
            throw new ConfigurationException(path + " in a body map must be the wire map: use RoutingPin.toMap().");
        }
        Map<String, Object> pin = require(body.get("routing"), path);
        String method = paymentMethod == null || paymentMethod.isEmpty() ? null : PaymentMethod.normalize(paymentMethod);
        if (PaymentMethod.BANK_TRANSFER.equals(method)) {
            throw new ConfigurationException("paymentMethod BANK_TRANSFER takes no " + path + ": the platform picks its single provider.");
        }
        if (blockProviderCode != null && pin.containsKey("providerCode") && !pin.get("providerCode").equals(blockProviderCode)) {
            throw new ConfigurationException(path + ".providerCode (" + pin.get("providerCode")
                    + ") must equal the method block's providerCode (" + blockProviderCode + ").");
        }
    }

    /**
     * Same as {@link #assertField(Map, String, String, Object)} for a body without a method block.
     *
     * @param body the body
     */
    public static void assertField(Map<?, ?> body) { assertField(body, "routing", null, null); }

    /**
     * {@code data.routing} of a payment response or detail ({@code requested}, {@code outcome}
     * ({@link RoutingPinOutcome}), {@code reason} ({@link RoutingPinReason}; an unknown value is returned as it is)).
     *
     * @param response the gateway envelope or its {@code data}
     * @return the routing result, or {@code null} when the payment carries no pin
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> result(Map<String, ?> response) {
        if (response == null) { return null; }
        Object data = response.containsKey("data") ? response.get("data") : response;
        if (!(data instanceof Map<?, ?> map) || !(map.get("routing") instanceof Map<?, ?> routing)) { return null; }
        return (Map<String, Object>) routing;
    }

    @Override
    public String toString() { return "RoutingPin" + toMap(); }
}
