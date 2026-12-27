package com.lunixi.sdk.wallet;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import com.lunixi.sdk.http.Route;

/**
 * The customer's own wallet routes ({@code /api/portal/v1/wallet/me/*}, plus the wallet e-mail change
 * {@code /api/portal/v1/wallet/auth/email-change*}), called by your server with a merchant-vouched
 * customer session ({@code client.wallet().portal(...)}). Every call carries {@code Authorization: Bearer
 * <accessToken>} AND the Ed25519 signature of the key that opened the session. The end user is the session's: no route
 * takes an end-user id. The table is the Node SDK's {@code WALLET_PORTAL_ROUTES}, row for row; {@link #CHECKS} holds
 * its {@code requiredQuery}, {@code rules}, {@code idempotencyKeyPattern} and {@code passThrough} keys.
 *
 * <p>A required {@code Idempotency-Key} here means the SDK requires one: the gateway passes it through on these money
 * routes and the step-up start refuses to run without it. The OTP channel is never sent (the platform policy decides
 * it).
 */
public final class WalletPortalRoutes {

    /** The step-up start takes a stable request key: 8–100 of {@code [A-Za-z0-9_-]}. */
    public static final Pattern ACTION_KEY_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{8,100}$");
    /** The step-up verification code: 6–10 digits. */
    public static final Pattern ACTION_CODE_PATTERN = Pattern.compile("^\\d{6,10}$");
    /** Phone verification start takes an optional key: 16–64 of {@code [A-Za-z0-9_-]}. */
    public static final Pattern PHONE_VERIFICATION_KEY_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{16,64}$");
    /** The e-mail change start takes a required key: 16–64 of {@code [A-Za-z0-9_-]}. */
    public static final Pattern CONTACT_CHANGE_KEY_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{16,64}$");
    /** The e-mail change codes (current and new address): 6–10 digits. */
    public static final Pattern CONTACT_CODE_PATTERN = Pattern.compile("^\\d{6,10}$");
    /** Loyalty redeem carries its idempotency key in the body: 8–128 characters. */
    public static final int REDEEM_KEY_MIN = 8;
    /** The longest loyalty redeem key. */
    public static final int REDEEM_KEY_MAX = 128;
    /** Body fields that carry a minor-unit amount string. */
    public static final List<String> AMOUNT_FIELDS = List.of("amount");

    /** Every portal route by name, in the Node table's order. */
    public static final Map<String, Route> ROUTES;
    /** The extra checks of the portal routes that have them. */
    public static final Map<String, WalletRouteChecks> CHECKS;

    private static final String BASE = "/api/portal/v1/wallet";
    private static final Pattern DATE = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}(T[\\d:.]+(Z|[+-]\\d{2}:\\d{2})?)?$");
    private static final Pattern STATUS = Pattern.compile("^[A-Z_]{3,24}$");
    private static final WalletFieldRule UUID = WalletFieldRule.pattern(WalletRoutes.UUID_PATTERN);
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final WalletFieldRule CURRENCY = WalletFieldRule.pattern(Pattern.compile("^[A-Za-z]{3,8}$"));

    static {
        Map<String, Route> routes = new LinkedHashMap<>();
        Map<String, WalletRouteChecks> checks = new LinkedHashMap<>();
        Map<String, WalletFieldRule> transfer = Map.of(
                "easyAddressResolutionId", UUID,
                "sourceWalletAccountId", UUID,
                "destinationWalletNo", WalletFieldRule.pattern(Pattern.compile("^\\d{10}$")),
                "destinationPhone", WalletFieldRule.pattern(Pattern.compile("^[+0-9 ()-]{8,20}$")),
                "currency", CURRENCY,
                "paymentPurpose", WalletFieldRule.text(64),
                "scheduleVersionId", WalletFieldRule.text(64),
                "feeQuoteToken", WalletFieldRule.text(2048),
                "locale", WalletFieldRule.text(8));

        routes.put("getMe", get("/me"));
        routes.put("getBalances", get("/me/balances"));
        routes.put("listWallets", get("/me/wallets"));
        routes.put("getLimits", get("/me/limits").withQuery("operationType", "currency"));
        checks.put("getLimits", WalletRouteChecks.rules(Map.of(
                "operationType", WalletFieldRule.pattern(Pattern.compile("^[A-Za-z0-9_]{1,32}$")),
                "currency", CURRENCY)));
        routes.put("getKycLevel", get("/me/kyc-level"));

        // Operations and receipts
        routes.put("listOperations", get("/me/operations").withQuery("operationType", "createdFrom", "createdTo",
                "search", "statuses", "walletAccountId", "status", "limit", "cursor"));
        Map<String, WalletFieldRule> listRules = new LinkedHashMap<>();
        listRules.put("operationType", WalletFieldRule.pattern(Pattern.compile("^[A-Z0-9_]{3,64}$")));
        listRules.put("createdFrom", WalletFieldRule.pattern(DATE));
        listRules.put("createdTo", WalletFieldRule.pattern(DATE));
        listRules.put("search", WalletFieldRule.text(140));
        listRules.put("statuses", WalletFieldRule.list(12, STATUS));
        listRules.put("walletAccountId", UUID);
        listRules.put("status", WalletFieldRule.pattern(STATUS));
        listRules.put("limit", WalletFieldRule.integer(1, 100));
        listRules.put("cursor", WalletFieldRule.text(512));
        checks.put("listOperations", WalletRouteChecks.rules(listRules));
        routes.put("getOperation", get("/me/operations/:operationId"));
        routes.put("getOperationReceipt", get("/me/operations/:operationId/receipt"));

        // Card top-up into my own wallet (3-D Secure)
        routes.put("startCardTopup", post("/me/topups/card").keyed()
                .withRequired("creditWalletAccountId", "amount", "currency")
                .withOptional("fundingCardId", "returnUrl", "buyer", "billingAddress", "shippingAddress"));
        checks.put("startCardTopup", WalletRouteChecks.rules(Map.of(
                "creditWalletAccountId", UUID,
                "currency", CURRENCY,
                "fundingCardId", UUID,
                "returnUrl", WalletFieldRule.text(2048)))
                .withPassThrough("buyer", "billingAddress", "shippingAddress"));
        routes.put("getTopup", get("/me/topups/:operationId"));

        // Wallet-to-wallet transfer
        routes.put("quoteW2W", post("/me/transfers/w2w/quote")
                .withRequired("sourceWalletAccountId", "amount", "currency")
                .withOptional("easyAddressResolutionId", "destinationWalletNo", "destinationPhone", "paymentPurpose"));
        checks.put("quoteW2W", WalletRouteChecks.rules(transfer));
        routes.put("initiateW2W", post("/me/transfers/w2w").keyed()
                .withRequired("sourceWalletAccountId", "amount", "currency")
                .withOptional("easyAddressResolutionId", "destinationWalletNo", "destinationPhone", "paymentPurpose",
                        "scheduleVersionId", "feeQuoteToken", "locale"));
        checks.put("initiateW2W", WalletRouteChecks.rules(transfer));
        routes.put("completeW2W", post("/me/transfers/w2w/:operationId/complete").keyed()
                .withRequired("integrityHash", "nonce").withOptional("otpCode", "trustedActionToken"));
        checks.put("completeW2W", WalletRouteChecks.rules(Map.of(
                "integrityHash", WalletFieldRule.text(128),
                "nonce", WalletFieldRule.text(64),
                "otpCode", WalletFieldRule.text(16),
                "trustedActionToken", WalletFieldRule.text(2048))));

        // Step-up of a money operation: wallet password + a code bound to the operation → trustedActionToken.
        routes.put("startOperationStepUp", post("/me/operations/:operationId/step-up").keyed()
                .withRequired("password").withOptional("locale"));
        checks.put("startOperationStepUp", WalletRouteChecks.rules(Map.of(
                "password", WalletFieldRule.length(1, 256),
                "locale", WalletFieldRule.text(8))).withKeyPattern(ACTION_KEY_PATTERN));
        routes.put("verifyOperationStepUp", post("/me/operations/:operationId/step-up/verify")
                .withRequired("challengeId", "code"));
        checks.put("verifyOperationStepUp", WalletRouteChecks.rules(Map.of(
                "challengeId", UUID,
                "code", WalletFieldRule.pattern(ACTION_CODE_PATTERN))));

        // Instant discount offer for a merchant DYNAMIC QR (a printed static QR is refused); the quoteId goes to payQr
        // as priceQuoteId.
        routes.put("priceQrPay", post("/me/qr/pay/price").withRequired("payload", "sourceWalletAccountId"));
        checks.put("priceQrPay", WalletRouteChecks.rules(Map.of(
                "payload", WalletFieldRule.text(2048),
                "sourceWalletAccountId", UUID)));
        // Pay a scanned QR (amount only for a static QR; a dynamic QR carries its own)
        routes.put("payQr", post("/me/qr/pay").keyed().withRequired("payload", "sourceWalletAccountId")
                .withOptional("amount", "locale", "priceQuoteId"));
        checks.put("payQr", WalletRouteChecks.rules(Map.of(
                "payload", WalletFieldRule.text(2048),
                "sourceWalletAccountId", UUID,
                "locale", WalletFieldRule.text(8),
                "priceQuoteId", WalletFieldRule.text(128))));
        routes.put("completeQrPay", post("/me/qr/pay/:qrId/complete").keyed()
                .withRequired("operationId", "integrityHash", "nonce").withOptional("otpCode", "trustedActionToken"));
        checks.put("completeQrPay", WalletRouteChecks.rules(Map.of(
                "operationId", UUID,
                "integrityHash", WalletFieldRule.text(256),
                "nonce", WalletFieldRule.text(128),
                "otpCode", WalletFieldRule.text(16),
                "trustedActionToken", WalletFieldRule.text(2048))));

        // Payment code shown at the till (customer-presented)
        routes.put("mintPaymentCode", post("/me/payment-code").withRequired("currency"));
        checks.put("mintPaymentCode", WalletRouteChecks.rules(Map.of("currency", CURRENCY)));
        routes.put("revokePaymentCode", route("DELETE", "/me/payment-code"));

        // Loyalty, cashback, tier
        routes.put("listLoyaltyPrograms", get("/me/loyalty/programs"));
        routes.put("getLoyaltyBalance", get("/me/loyalty/balance").withQuery("loyaltyProgramId", "lotLimit"));
        checks.put("getLoyaltyBalance", WalletRouteChecks.rules(Map.of(
                "loyaltyProgramId", UUID,
                "lotLimit", WalletFieldRule.integer(1, 500))).withRequiredQuery("loyaltyProgramId"));
        routes.put("getLoyaltyHistory", get("/me/loyalty/history").withQuery("loyaltyProgramId", "limit"));
        checks.put("getLoyaltyHistory", WalletRouteChecks.rules(Map.of(
                "loyaltyProgramId", UUID,
                "limit", WalletFieldRule.integer(1, 200))).withRequiredQuery("loyaltyProgramId"));
        // The redeem idempotency key travels in the body (idempotencyKey), not as a header.
        routes.put("redeemLoyaltyPoints", post("/me/loyalty/redeem")
                .withRequired("loyaltyProgramId", "walletAccountId", "points", "idempotencyKey"));
        checks.put("redeemLoyaltyPoints", WalletRouteChecks.rules(Map.of(
                "loyaltyProgramId", UUID,
                "walletAccountId", UUID,
                "points", WalletFieldRule.pattern(Pattern.compile("^\\d{1,19}$")),
                "idempotencyKey", WalletFieldRule.length(REDEEM_KEY_MIN, REDEEM_KEY_MAX))));
        routes.put("getCashback", get("/me/cashback").withQuery("limit"));
        checks.put("getCashback", WalletRouteChecks.rules(Map.of("limit", WalletFieldRule.integer(1, null))));
        routes.put("getTier", get("/me/tier"));

        // Phone verification of the session's identity (always by SMS).
        routes.put("startPhoneVerification", post("/me/phone-verification/start").optionalKey()
                .withOptional("locale"));
        checks.put("startPhoneVerification", WalletRouteChecks.rules(Map.of(
                "locale", WalletFieldRule.pattern(WalletRoutes.LOCALE_PATTERN)))
                .withKeyPattern(PHONE_VERIFICATION_KEY_PATTERN));
        routes.put("completePhoneVerification", post("/me/phone-verification/complete")
                .withRequired("challengeId", "code"));
        checks.put("completePhoneVerification", WalletRouteChecks.rules(Map.of(
                "challengeId", UUID,
                "code", WalletFieldRule.pattern(Pattern.compile("^\\d{4,10}$")))));

        // Wallet e-mail change (the address codes go to): wallet password + a code to the current address, then a
        // code to the new address. Completion answers reauthRequired: true (the platform ends the sessions).
        routes.put("startEmailChange", post("/auth/email-change").keyed()
                .withRequired("newEmail", "password").withOptional("locale"));
        checks.put("startEmailChange", WalletRouteChecks.rules(Map.of(
                "newEmail", WalletFieldRule.pattern(EMAIL).withMax(160),
                "password", WalletFieldRule.length(1, 256),
                "locale", WalletFieldRule.text(8))).withKeyPattern(CONTACT_CHANGE_KEY_PATTERN));
        routes.put("getEmailChange", get("/auth/email-change/:changeId"));
        routes.put("resendEmailChange", post("/auth/email-change/:changeId/resend").withOptional("locale"));
        checks.put("resendEmailChange", WalletRouteChecks.rules(Map.of("locale", WalletFieldRule.text(8))));
        routes.put("verifyCurrentEmailChange", post("/auth/email-change/:changeId/current")
                .withRequired("code").withOptional("locale"));
        checks.put("verifyCurrentEmailChange", WalletRouteChecks.rules(Map.of(
                "code", WalletFieldRule.pattern(CONTACT_CODE_PATTERN),
                "locale", WalletFieldRule.text(8))));
        routes.put("completeEmailChange", post("/auth/email-change/:changeId/complete")
                .withRequired("code").withOptional("locale"));
        checks.put("completeEmailChange", WalletRouteChecks.rules(Map.of(
                "code", WalletFieldRule.pattern(CONTACT_CODE_PATTERN),
                "locale", WalletFieldRule.text(8))));

        ROUTES = Collections.unmodifiableMap(routes);
        CHECKS = Collections.unmodifiableMap(checks);
    }

    private WalletPortalRoutes() {
    }

    /**
     * @param name a portal route name, e.g. {@code getMe}
     * @return the route
     * @throws IllegalArgumentException for an unknown name
     */
    public static Route route(String name) {
        Route route = ROUTES.get(name);
        if (route == null) {
            throw new IllegalArgumentException("Unknown wallet portal route " + name);
        }
        return route;
    }

    /**
     * @param name a portal route name
     * @return its extra checks ({@link WalletRouteChecks#NONE} when it has none)
     */
    public static WalletRouteChecks checks(String name) {
        return CHECKS.getOrDefault(name, WalletRouteChecks.NONE);
    }

    private static Route get(String path) {
        return route("GET", path);
    }

    private static Route post(String path) {
        return route("POST", path);
    }

    private static Route route(String method, String path) {
        return Route.of(method, BASE + path);
    }
}
