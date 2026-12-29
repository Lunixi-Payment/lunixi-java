package com.lunixi.sdk.wallet;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import com.lunixi.sdk.http.Route;

/**
 * The single description of every wallet route the SDK calls ({@code /api/v1/wallet/*}): method, path template,
 * whether the gateway requires an {@code Idempotency-Key}, and the body and query fields the gateway DTO accepts.
 * {@link WalletClient} checks each call against it before sending (the gateway runs with
 * {@code forbidNonWhitelisted}, so an unknown body key would be a 400). The table is the Node SDK's
 * {@code WALLET_ROUTES}, row for row, and the shared catalog's {@code WALLET_ROUTES} group.
 */
public final class WalletRoutes {

    /** Minor units as a digit string: {@code "12550"} is 125.50 TRY. Never a JSON number. */
    public static final Pattern AMOUNT_PATTERN = Pattern.compile("^\\d{1,18}$");
    /** The gateway trims the header and accepts 1–128 characters. */
    public static final int IDEMPOTENCY_KEY_MAX = 128;
    /** Body fields that carry a minor-unit amount string. */
    public static final List<String> AMOUNT_FIELDS = List.of("amount");

    /**
     * The fields of a nested row / item list the gateway validates element by element.
     *
     * @param field    the body field holding the list
     * @param required fields each element needs
     * @param optional other fields an element may carry
     */
    public record NestedFields(String field, List<String> required, List<String> optional) {
        public NestedFields {
            required = List.copyOf(required);
            optional = List.copyOf(optional);
        }
    }

    /** Nested list rules by route name. */
    public static final Map<String, NestedFields> NESTED_FIELDS = Map.of(
            "importCorporateEmployees", new NestedFields("rows", List.of("phone"),
                    List.of("displayName", "externalCustomerId", "kycRef")),
            "offboardCorporateEmployees", new NestedFields("rows", List.of(),
                    List.of("endUserId", "externalCustomerId")),
            "createBulkPayout", new NestedFields("items", List.of("targetType", "targetRef", "amount"),
                    List.of("beneficiaryName")));

    /** A uuid (the Node SDK's {@code UUID_PATTERN}, case-insensitive). */
    public static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$", Pattern.CASE_INSENSITIVE);
    /**
     * The plugin installation id ({@code clientInstanceId}; one per installation, stable): the customer's MERCHANT
     * device is derived from it.
     */
    public static final Pattern CLIENT_INSTANCE_ID_PATTERN = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._:-]{7,127}$");
    /**
     * The device name the customer sees ({@code clientLabel}, "Mağaza: example.com"): 2–64 characters, starts with a
     * letter or digit, no {@code < > { } "} and no line break. It is not a trust source; the shop name in the message
     * comes from your registered organization name.
     */
    public static final Pattern CLIENT_LABEL_PATTERN =
            Pattern.compile("^[\\p{L}\\p{N}][^<>{}\"\\r\\n\\u0000-\\u001f\\u007f]{1,63}$");
    /** {@code locale} of the customer session routes. */
    public static final Pattern LOCALE_PATTERN = Pattern.compile("^[a-z]{2,3}(-[A-Za-z]{2,4})?$");
    /** The session code the customer types: 4–10 digits, a string. */
    public static final Pattern SESSION_CODE_PATTERN = Pattern.compile("^\\d{4,10}$");
    private static final Pattern REFRESH_TOKEN_PATTERN = Pattern.compile("^at_custr_[\\s\\S]*$");

    /**
     * Per-field checks of the customer session routes, run before sending (the gateway DTO rules). Strings only;
     * lengths are UTF-16 code units, as the gateway counts.
     */
    public static final Map<String, WalletFieldRule> CUSTOMER_SESSION_RULES = Map.ofEntries(
            Map.entry("programId", WalletFieldRule.pattern(UUID_PATTERN)),
            Map.entry("externalCustomerId", WalletFieldRule.length(1, 128).trimmed()),
            Map.entry("clientInstanceId", WalletFieldRule.pattern(CLIENT_INSTANCE_ID_PATTERN)),
            Map.entry("clientLabel", WalletFieldRule.pattern(CLIENT_LABEL_PATTERN).trimmed()),
            Map.entry("locale", WalletFieldRule.pattern(LOCALE_PATTERN)),
            Map.entry("password", WalletFieldRule.length(1, 256)),
            Map.entry("challengeId", WalletFieldRule.pattern(UUID_PATTERN)),
            Map.entry("code", WalletFieldRule.pattern(SESSION_CODE_PATTERN)),
            Map.entry("newPassword", WalletFieldRule.length(8, 256)),
            Map.entry("refreshToken", WalletFieldRule.pattern(REFRESH_TOKEN_PATTERN).withMax(200)),
            Map.entry("reason", WalletFieldRule.oneOf(WalletValues.CustomerSessionRevokeReason.ALL)));

    /** Every route by name, in the Node table's order. */
    public static final Map<String, Route> ROUTES;

    /** The {@code requiredQuery} / {@code rules} of the routes that have them. */
    public static final Map<String, WalletRouteChecks> CHECKS;

    private static final List<String> PAGE_QUERY = List.of("limit", "cursor");
    private static final String BASE = "/api/v1/wallet";
    private static final String[] IBAN_REQUIRED = {
        "endUserId", "sourceWalletAccountId", "beneficiaryName", "iban", "amount", "currency"};
    private static final String[] IBAN_INITIATE_OPTIONAL = {
        "bankCode", "paymentPurpose", "scheduleVersionId", "feeQuoteToken", "otpDestination", "otpChannel", "locale"};

    static {
        Map<String, Route> routes = new LinkedHashMap<>();
        routes.put("ping", get("/ping"));

        routes.put("listMyPrograms", get("/programs/me"));
        routes.put("setCollectionAnchor", route("PUT", "/programs/:programId/collection-anchor")
                .withOptional("collectionEndUserId", "reason", "expectedVersion"));

        // phone: required for PERSONAL; a BUSINESS end user without it needs externalCustomerId.
        routes.put("createEndUser", post("/end-users").keyed()
                .withRequired("programId", "accountType")
                .withOptional("phone", "externalCustomerId", "kycRef", "kycLevelCache", "displayName",
                        "corporateAccountId", "defaultCurrency", "customerContact", "referralCode", "deviceRef"));
        routes.put("listEndUsers", get("/end-users").withQuery(List.of("programId", "accountType", "status",
                "corporateAccountId", "merchantCategoryState"), PAGE_QUERY.toArray(String[]::new)));
        routes.put("getEndUserByExternalId", get("/end-users/by-external/:externalCustomerId")
                .withQuery("programId"));
        routes.put("getEndUser", get("/end-users/:endUserId"));
        routes.put("freezeEndUser", post("/end-users/:endUserId/freeze").keyed().withOptional("reason"));
        routes.put("closeEndUser", post("/end-users/:endUserId/close").keyed().withOptional("reason"));
        routes.put("reopenEndUser", post("/end-users/:endUserId/reopen").keyed()
                .withOptional("reason", "externalCustomerId"));
        routes.put("getBalances", get("/end-users/:endUserId/balances"));
        routes.put("getKycLevel", get("/end-users/:endUserId/kyc-level"));
        routes.put("updateKycLevel", route("PUT", "/end-users/:endUserId/kyc-level").keyed()
                .withRequired("kycLevel", "sourceRef")
                .withOptional("externalCustomerId", "programId", "reason", "effectiveAt", "expectedCurrentLevel"));
        routes.put("getLimits", get("/end-users/:endUserId/limits").withQuery("operationType", "currency"));
        routes.put("createWallet", post("/end-users/:endUserId/wallets").keyed().withOptional("name", "currencies"));
        // Saved funding cards of the end user (read wallet:enduser:read, add / delete wallet:enduser:manage). The
        // setup takes the card top-up's buyer / billing rule; the result comes as wallet.funding_card.added / .failed.
        routes.put("startFundingCardSetup", post("/end-users/:endUserId/funding-cards/setup").keyed()
                .withRequired("buyer", "billingAddress").withOptional("returnUrl", "shippingAddress"));
        routes.put("getFundingCardSetup", get("/end-users/:endUserId/funding-cards/setups/:setupId"));
        routes.put("listFundingCards", get("/end-users/:endUserId/funding-cards"));
        routes.put("deleteFundingCard", route("DELETE", "/end-users/:endUserId/funding-cards/:cardId"));

        routes.put("createWalletAccount", post("/wallets/:walletId/accounts").keyed().withRequired("currency"));
        routes.put("lookupWallet", post("/wallets/lookup").withOptional("programId", "phone", "walletNo"));

        routes.put("listDepositInstructions", get("/end-users/:endUserId/deposit-instructions"));
        routes.put("createDepositInstruction", post("/end-users/:endUserId/deposit-instructions")
                .withRequired("walletAccountId").withOptional("currency"));
        routes.put("simulateInboundCredit", post("/bank-integrations/inbound-credits")
                .withRequired("programId", "railId", "amount", "currency", "rawReference")
                .withOptional("senderName", "senderIban", "creditedIban", "receiptNumber"));

        routes.put("createCorporateAccount", post("/corporate-accounts").keyed()
                .withRequired("programId", "code", "name", "ownerEndUserId").withOptional("fundingCurrency"));
        routes.put("listCorporateAccounts", get("/corporate-accounts")
                .withQuery(List.of("programId", "status"), PAGE_QUERY.toArray(String[]::new)));
        routes.put("importCorporateEmployees", post("/corporate-accounts/:corporateAccountId/employees/import")
                .keyed().withRequired("rows"));
        routes.put("offboardCorporateEmployees", post("/corporate-accounts/:corporateAccountId/employees/offboard")
                .keyed().withRequired("rows").withOptional("reason"));

        routes.put("quoteFees", post("/fees/quote")
                .withRequired("programId", "operationType", "currency", "amount")
                // endUserId: fee rules for this customer + a signed feeQuoteToken in the answer.
                // merchantCode (4 digits), spendRegion, cardEntryMode: card spending (operationType CARD_AUTH)
                // only; the gateway refuses them otherwise.
                .withOptional("at", "endUserId", "rail", "recipientType", "merchantEndUserId",
                        "merchantCode", "spendRegion", "cardEntryMode"));

        routes.put("quoteW2W", post("/transfers/w2w/quote")
                .withRequired("endUserId", "sourceWalletAccountId", "amount", "currency")
                .withOptional("destinationWalletNo", "destinationPhone", "paymentPurpose"));
        routes.put("initiateW2W", post("/transfers/w2w").keyed()
                .withRequired("endUserId", "sourceWalletAccountId", "amount", "currency")
                .withOptional("destinationWalletNo", "destinationPhone", "paymentPurpose", "scheduleVersionId",
                        "feeQuoteToken", "otpDestination", "otpChannel", "locale"));
        routes.put("completeW2W", complete("/transfers/w2w/:operationId/complete"));
        // Sends the code again: merchant-API transfers waiting for the code only; no key.
        routes.put("resendW2WOtp", post("/transfers/w2w/:operationId/otp/resend")
                .withRequired("endUserId").withOptional("otpDestination", "locale"));
        // Cancels a merchant-API transfer that is not completed (FAILED, WALLET_TRANSFER_CANCELLED); no key.
        routes.put("cancelW2W", post("/transfers/w2w/:operationId/cancel").withRequired("endUserId"));

        routes.put("quoteW2Iban", post("/transfers/w2iban/quote").withRequired(IBAN_REQUIRED)
                .withOptional("bankCode", "paymentPurpose"));
        routes.put("initiateW2Iban", post("/transfers/w2iban").keyed().withRequired(IBAN_REQUIRED)
                .withOptional(IBAN_INITIATE_OPTIONAL));
        routes.put("completeW2Iban", complete("/transfers/w2iban/:operationId/complete"));

        routes.put("quoteBankWithdrawal", post("/withdrawals/bank/quote").withRequired(IBAN_REQUIRED)
                .withOptional("bankCode", "paymentPurpose"));
        routes.put("initiateBankWithdrawal", post("/withdrawals/bank").keyed().withRequired(IBAN_REQUIRED)
                .withOptional(IBAN_INITIATE_OPTIONAL));
        routes.put("completeBankWithdrawal", complete("/withdrawals/bank/:operationId/complete"));
        routes.put("getWithdrawal", get("/withdrawals/:operationId"));

        routes.put("listOperations", get("/operations").withQuery(List.of("endUserId", "walletAccountId", "status",
                "operationType", "destinationWalletAccountId", "participantWalletAccountId", "createdFrom", "createdTo",
                "orderRefPrefix", "idempotencyKey"), PAGE_QUERY.toArray(String[]::new)));
        routes.put("getOperation", get("/operations/:operationId"));
        routes.put("getOperationReceipt", get("/operations/:operationId/receipt"));

        // The payment provider requires the buyer and billing address (buyer.ip: the user's browser IP);
        // a missing field is 400 payment.order.field_required with the paths in details.fields.
        routes.put("startCardTopup", post("/topups/card").keyed()
                .withRequired("creditWalletAccountId", "amount", "currency", "buyer", "billingAddress")
                .withOptional("fundingMerchantId", "savedCardUserKey", "savedCardToken", "savedConsumerToken",
                        "savedPublicCardStorageToken", "returnUrl", "shippingAddress", "paymentMethods",
                        "fundingCardId", "endUserId", "force3D"));
        routes.put("getTopup", get("/topups/:operationId"));
        // The gateway DTO marks approverPrincipal optional, but the wallet service refuses the refund without it.
        routes.put("refundTopup", post("/topups/:operationId/refund")
                .withRequired("reason", "requesterPrincipal", "approverPrincipal"));
        routes.put("agentTopup", post("/agent-topups").keyed()
                .withRequired("agentId", "creditWalletAccountId", "amount", "currency"));

        routes.put("requestPayment", post("/payments/buy").keyed()
                .withRequired("amount", "currency", "paymentPurpose", "basketItems")
                .withOptional("buyerWalletNo", "buyerPhone", "orderRef", "cashierRef", "otpDestination",
                        "otpChannel", "locale", "orderDescription", "couponCode", "pointsToUse", "priceQuoteId"));
        // Platform payment (wallet:payment:platform): no cashierRef, no businessAccountId.
        routes.put("requestPlatformPayment", post("/payments/platform/buy").keyed()
                .withRequired("amount", "currency", "paymentPurpose", "basketItems", "businessExternalCustomerId")
                .withOptional("buyerWalletNo", "buyerPhone", "buyerExternalCustomerId", "orderRef", "otpDestination",
                        "otpChannel", "locale", "orderDescription", "couponCode", "pointsToUse", "priceQuoteId"));
        // Coupon / points preview at payment: reserves nothing; fees and tax are not part of it.
        routes.put("quotePaymentDiscount", post("/payments/quote").withRequired("amount", "currency")
                .withOptional("buyerWalletNo", "buyerPhone", "couponCode", "pointsToUse"));
        // Instant discount at the till before payment (applyMode INSTANT): the same basket check as a payment, no
        // businessAccountId; the answer's quoteId (2 minutes, single use, null without a campaign) goes to the payment
        // as priceQuoteId.
        routes.put("priceBasket", post("/baskets/price").withRequired("amount", "currency", "basketItems")
                .withOptional("buyerWalletNo", "buyerPhone", "paymentCode", "orderDescription"));
        routes.put("approvePayment", post("/payments/:operationId/approve").keyed()
                .withRequired("buyerEndUserId", "integrityHash", "nonce").withOptional("otpCode",
                        "trustedActionToken"));
        // No pointsToUse: the customer attaches points to the payment code in the app (400 WALLET_POINTS_NOT_ACCEPTED).
        routes.put("collectByCode", post("/collect").keyed().withRequired("code", "amount", "currency", "basketItems")
                .withOptional("orderRef", "paymentPurpose", "locale", "orderDescription", "couponCode",
                        "priceQuoteId"));
        routes.put("getPayment", get("/payments/:operationId"));
        routes.put("refundPayment", post("/payments/:operationId/refund").keyed()
                .withOptional("amount", "currency", "orderRef", "reason", "items"));
        routes.put("getBusinessCommission", get("/business-accounts/:businessAccountId/commission"));

        routes.put("createQr", post("/qr").keyed().withRequired("qrType", "currency")
                // basketItems / orderDescription: MERCHANT_DYNAMIC only, where basketItems is required.
                .withOptional("targetEndUserId", "targetExternalCustomerId", "programId", "amount",
                        "expiresInSeconds", "metadata", "basketItems", "orderDescription"));
        routes.put("listQr", get("/qr").withQuery(List.of("programId", "qrType", "status", "targetEndUserId"),
                PAGE_QUERY.toArray(String[]::new)));
        routes.put("getQr", get("/qr/:qrId"));
        routes.put("getQrImage", get("/qr/:qrId/image").asBinary().withQuery("format", "scale"));
        routes.put("revokeQr", post("/qr/:qrId/revoke"));
        routes.put("parseQr", post("/qr/parse").withRequired("payload"));

        routes.put("createBulkPayout", post("/bulk-payouts").keyed()
                .withRequired("programId", "sourceWalletAccountId", "currency", "items").withOptional("reason"));
        routes.put("listBulkPayouts", get("/bulk-payouts").withQuery("programId", "status", "limit"));
        routes.put("getBulkPayout", get("/bulk-payouts/:batchId"));
        routes.put("listBulkPayoutItems", get("/bulk-payouts/:batchId/items").withQuery("status", "limit"));
        routes.put("submitBulkPayout", post("/bulk-payouts/:batchId/submit"));
        routes.put("approveBulkPayout", post("/bulk-payouts/:batchId/approve").withRequired("approve")
                .withOptional("reason"));
        routes.put("rejectBulkPayout", post("/bulk-payouts/:batchId/reject").withOptional("reason"));
        routes.put("processBulkPayout", post("/bulk-payouts/:batchId/process"));
        routes.put("retryFailedBulkPayout", post("/bulk-payouts/:batchId/retry-failed"));

        // Event rewards (reads and event reports).
        routes.put("listRewardEventTypes", get("/reward-event-types").withQuery("programId", "status"));
        routes.put("submitRewardEvent", post("/reward-events")
                .withRequired("programId", "eventTypeCode", "eventId", "endUserId", "occurredAt")
                .withOptional("attributes", "triggeringOperationId", "deviceRef", "attestation"));
        routes.put("dryRunRewardEvent", post("/reward-events/dry-run")
                .withRequired("programId", "eventTypeCode", "eventId", "endUserId", "occurredAt")
                .withOptional("attributes", "triggeringOperationId", "deviceRef", "attestation"));
        routes.put("attestRewardEvent", post("/reward-events/:rewardEventId/attestation")
                .withRequired("attestation"));
        routes.put("listRewardEvents", get("/reward-events")
                .withQuery("programId", "endUserId", "status", "eventTypeCode", "limit"));
        routes.put("getRewardEvent", get("/reward-events/:rewardEventId"));
        routes.put("cancelRewardEvent", post("/reward-events/:rewardEventId/cancel").withOptional("reason"));
        routes.put("listRewardAwards", get("/reward-awards")
                .withQuery("campaignId", "status", "endUserId", "beneficiaryRole", "limit"));
        routes.put("listRewardGrants", get("/reward-grants")
                .withQuery("campaignId", "endUserId", "status", "sourceKind", "limit"));
        routes.put("exportRewardGrants", get("/reward-grants/export")
                .withQuery("from", "to", "campaignId", "limit", "cursor"));
        routes.put("getEarnOpportunities", get("/end-users/:endUserId/earn-opportunities")
                .withQuery("programId", "language", "merchantId"));
        routes.put("listEndUserRewardHistory", get("/end-users/:endUserId/reward-history")
                .withQuery("language", "limit", "cursor", "kinds"));

        // Promo credit, granted from a campaign budget.
        routes.put("grantPromoCredit", post("/promo-credits")
                .keyed()
                .withRequired("programId", "campaignId", "endUserId", "amountMinor", "reasonCode", "externalRef")
                .withOptional("reasonText"));
        routes.put("listPromoCredits", get("/promo-credits").withQuery("campaignId", "endUserId", "status", "limit"));
        routes.put("reversePromoCredit", post("/promo-credits/:promoCreditId/reverse").withOptional("reason"));

        // Unified reward ledger: every reward type in one stream; types comma-separated.
        routes.put("exportRewardLedger", get("/reward-ledger/export")
                .withQuery("from", "to", "campaignId", "endUserId", "types", "limit", "cursor"));

        // Customer groups (segments): lists, members, bulk add / remove on a manual group.
        routes.put("listSegments", get("/segments")
                .withQuery("programId"));
        routes.put("listSegmentMembers", get("/segments/:segmentId/members")
                .withQuery("limit", "cursor"));
        routes.put("addSegmentMembers", post("/segments/:segmentId/members")
                .keyed()
                .withRequired("endUserIds", "reason"));
        routes.put("removeSegmentMembers", post("/segments/:segmentId/members/remove")
                .keyed()
                .withRequired("endUserIds", "reason"));

        // Loyalty: summary (points, expiring points, tier, badges), points ledger, redeem.
        routes.put("getLoyaltySummary", get("/end-users/:endUserId/loyalty")
                .withQuery("loyaltyProgramId", "expiringWithinDays"));
        routes.put("listLoyaltyLedger", get("/end-users/:endUserId/loyalty/ledger")
                .withQuery("loyaltyProgramId", "limit", "cursor"));
        routes.put("redeemLoyaltyPoints", post("/end-users/:endUserId/loyalty/redeem")
                .keyed()
                .withRequired("loyaltyProgramId", "walletAccountId", "points"));

        // Referrals (invite and earn).
        routes.put("getOrCreateReferralCode", post("/end-users/:endUserId/referral-code"));
        routes.put("setCustomReferralCode", route("PUT", "/end-users/:endUserId/referral-code")
                .withRequired("referralCode")
                .withOptional("campaignId"));
        routes.put("getEndUserReferral", get("/end-users/:endUserId/referral").withQuery("language"));
        routes.put("createReferralInvite", post("/end-users/:endUserId/referral-invites").withRequired("phone")
                .withOptional("sendSms", "language"));
        routes.put("listReferralInvites", get("/end-users/:endUserId/referral-invites").withQuery("limit"));
        routes.put("validateReferralCode", get("/referral-codes/:code").withQuery("programId", "language"));
        routes.put("attachReferral", post("/referrals/attach")
                .withRequired("refereeEndUserId")
                .withOptional("referralCode", "referrerEndUserId", "deviceRef"));
        routes.put("getReferralFunnel", get("/referrals/funnel").withQuery("programId", "campaignId", "from", "to"));
        routes.put("listTopReferrers", get("/referrals/top-referrers")
                .withQuery("programId", "campaignId", "from", "to", "limit"));
        routes.put("listReferrals", get("/referrals")
                .withQuery("programId", "campaignId", "status", "reason", "referrerEndUserId", "refereeEndUserId",
                        "from", "to", "cursor", "limit"));
        routes.put("getReferral", get("/referrals/:referralId"));

        // Coupons.
        routes.put("redeemCoupon", post("/coupons/redeem")
                .keyed()
                .withRequired("programId", "endUserId")
                .withOptional("couponCode", "qrPayload", "channel", "requestRef"));
        // "Get the code" (wallet:reward:event): the same requestRef returns the same code; none left is 409.
        routes.put("claimCouponCode", post("/campaigns/:campaignId/claim-code")
                .withRequired("programId", "endUserId")
                .withOptional("requestRef", "language"));
        routes.put("listEndUserCoupons", get("/end-users/:endUserId/coupons").withQuery("programId", "language"));
        routes.put("createCouponCode", post("/campaigns/:campaignId/coupon-codes")
                .withRequired("code")
                .withOptional("maxRedemptions", "validFrom", "validUntil"));
        routes.put("generateCouponCodes", post("/campaigns/:campaignId/coupon-codes/generate")
                .keyed()
                .withRequired("count")
                .withOptional("length", "prefix", "validFrom", "validUntil"));
        routes.put("listCouponCodes", get("/campaigns/:campaignId/coupon-codes")
                .withQuery("status", "batchId", "beforeId", "limit"));
        routes.put("setCouponCodeStatus", post("/coupon-codes/:couponCodeId/status").withRequired("status"));
        routes.put("getCouponCodeQr", get("/coupon-codes/:couponCodeId/qr"));
        routes.put("listCouponRedemptions", get("/coupon-redemptions")
                .withQuery("campaignId", "endUserId", "status", "limit", "channel"));
        // Partner coupons (a partner key, permission wallet:coupon:partner).
        routes.put("verifyPartnerCoupon", post("/coupons/partner/verify").withRequired("programId", "couponCode"));
        routes.put("redeemPartnerCoupon", post("/coupons/partner/redeem").keyed()
                .withRequired("programId", "couponCode").withOptional("partnerReference"));

        // Quests.
        routes.put("listEndUserQuests", get("/end-users/:endUserId/quests").withQuery("programId", "language"));
        routes.put("listQuestProgress", get("/quest-progress")
                .withQuery("campaignId", "endUserId", "status", "limit"));

        // Leaderboards.
        routes.put("getLeaderboard", get("/leaderboards/:campaignId").withQuery("periodId", "endUserId"));
        routes.put("listLeaderboardPeriods", get("/campaigns/:campaignId/leaderboard-periods").withQuery("limit"));
        routes.put("listLeaderboardStandings", get("/leaderboard-periods/:periodId/standings")
                .withQuery("afterRank", "limit"));

        // Campaigns through the API (permission wallet:campaign:api). Approval stays in the panel (four eyes);
        // a business-funded budget is confirmed with the business's one-time code.
        routes.put("listCampaignTemplates", get("/campaign-templates"));
        routes.put("createCampaignFromTemplate", post("/campaign-templates/campaigns")
                .withRequired("templateKey", "programId", "name", "asset", "rewardQuantity")
                .withOptional("eventTypeCode", "minAmountMinor", "rewardType", "rewardOptions", "payerType",
                        "payerAccountRef", "totalBudgetMinor", "startsAt", "endsAt", "displayMetadata",
                        "refereeRewardQuantity", "bonusQuantity", "tierEveryN", "basketMatch", "rewardBasketMatch"));
        routes.put("listCampaigns", get("/campaigns").withQuery("programId", "kind", "merchantId"));
        routes.put("createCampaign", post("/campaigns")
                .withRequired("programId", "name", "asset")
                .withOptional("payerType", "payerAccountRef", "accrualTiming", "accrualDelayDays", "startsAt",
                        "endsAt", "stackable", "priority", "exclusiveGroup", "perOperationCapMinor",
                        "minTransactionAmountMinor", "totalBudgetMinor", "perUserCapMinor", "displayMetadata",
                        "ruleSet", "calculatorType", "calculatorParams", "kind", "rewardForm", "rewardTransferable",
                        "rewardExpiryDays", "rewardConfig", "rewardLimits", "reviewTimeoutHours",
                        "reviewTimeoutAction", "budgetAlertPercent", "paidRewardOnReversal", "rewardType",
                        "rewardOptions", "variants", "ownerMerchantId", "rewardSpendScope", "applyMode",
                        "redemptionChannel", "partnerName"));
        routes.put("getCampaign", get("/campaigns/:campaignId"));
        routes.put("copyCampaign", post("/campaigns/:campaignId/copy").withOptional("name", "startsAt", "endsAt"));
        routes.put("createCampaignVersion", post("/campaigns/:campaignId/versions")
                .withOptional("ruleSet", "calculatorType", "calculatorParams", "rewardConfig", "rewardSpendScope",
                        "applyMode"));
        routes.put("updateCampaignVersion", route("PATCH", "/campaign-versions/:versionId")
                .withOptional("ruleSet", "calculatorType", "calculatorParams", "rewardConfig", "rewardSpendScope",
                        "applyMode"));
        routes.put("submitCampaignVersion", post("/campaign-versions/:versionId/submit"));
        routes.put("setCampaignStatus", post("/campaigns/:campaignId/status").withRequired("targetStatus"));
        routes.put("resumeCampaign", post("/campaigns/:campaignId/resume"));
        routes.put("updateCampaignDisplay", route("PUT", "/campaigns/:campaignId/display")
                .withRequired("displayMetadata"));
        routes.put("updateCampaignEngagementSettings", route("PUT", "/campaigns/:campaignId/engagement-settings")
                .withOptional("rewardType", "rewardOptions", "variants"));
        routes.put("updateCampaignCouponPaymentSettings", route("PUT", "/campaigns/:campaignId/coupon-payment")
                .withRequired("usableAtPayment").withOptional("minPaymentAmountMinor"));
        routes.put("requestSponsorActivation", post("/campaign-versions/:versionId/sponsor-activation"));
        routes.put("resendSponsorCode", post("/sponsor-requests/:requestId/resend"));
        routes.put("confirmSponsorCode", post("/sponsor-requests/:requestId/confirm").withRequired("code"));
        routes.put("cancelSponsorRequest", post("/sponsor-requests/:requestId/cancel"));
        routes.put("getSponsorBudget", get("/campaigns/:campaignId/sponsor-budget"));
        routes.put("increaseSponsorBudget", post("/campaigns/:campaignId/sponsor-budget/increase")
                .withRequired("newTotalBudgetMinor"));
        routes.put("decreaseSponsorBudget", post("/campaigns/:campaignId/sponsor-budget/decrease")
                .withRequired("newTotalBudgetMinor"));
        routes.put("getCampaignEngagementReport", get("/campaigns/:campaignId/engagement-report")
                .withQuery("from", "to"));
        // Budget change of a live campaign you fund yourself (not business-funded); another person approves it in
        // the panel.
        routes.put("requestCampaignBudgetChange", post("/campaigns/:campaignId/budget-changes")
                .withRequired("newBudgetMinor", "reason"));
        routes.put("listCampaignBudgetChanges", get("/campaigns/:campaignId/budget-changes")
                .withQuery("status", "limit"));
        // Campaign announcement: sent once when the campaign first goes live; changeable only before that.
        routes.put("getCampaignAnnouncement", get("/campaigns/:campaignId/announcement"));
        routes.put("setCampaignAnnouncement", route("PUT", "/campaigns/:campaignId/announcement")
                .withRequired("channels", "audience", "title", "body").withOptional("segmentId", "sendAt"));
        routes.put("removeCampaignAnnouncement", route("DELETE", "/campaigns/:campaignId/announcement"));
        routes.put("previewCampaignAnnouncement", post("/campaigns/:campaignId/announcement/preview")
                .withRequired("channels", "audience", "title", "body").withOptional("segmentId", "sendAt"));

        // Top-up by open banking / request-to-pay / shopping loan (method); the loan steps follow the operation
        // the method top-up returned.
        routes.put("getProgramTopupMethods", get("/programs/:programId/topup-methods"));
        routes.put("listMethodTopupBanks", get("/topups/method/banks").withQuery("programId", "method"));
        routes.put("startMethodTopup", post("/topups/method")
                .keyed()
                .withRequired("method", "creditWalletAccountId", "amount", "currency")
                .withOptional("returnUrl", "bankCode", "iban", "accountHolderName", "buyer", "billingAddress",
                        "shippingAddress"));
        routes.put("startLoanTopupVerification", post("/topups/:operationId/loan/verification")
                .withRequired("identityNumber", "birthDate", "phone"));
        // A new code for the started verification (no body): 429 WALLET_OTP_COOLDOWN within 60 seconds,
        // 429 WALLET_OTP_RESEND_LIMIT after five codes.
        routes.put("resendLoanTopupVerification", post("/topups/:operationId/loan/verification/resend"));
        routes.put("getLoanTopupOffers", post("/topups/:operationId/loan/offers")
                .withRequired("verificationId", "code"));
        // consent: {textId, version, acceptedAt} of the loan consent text the customer accepted.
        routes.put("startLoanTopupOffer", post("/topups/:operationId/loan/start").keyed().withRequired("offerId")
                .withOptional("consent"));

        // Merchant-vouched customer session (permission wallet:customer-session:create). No end-user id, identity
        // id, tenant, channel or shop name in the body (400).
        routes.put("startCustomerSession", post("/customer-sessions").keyed()
                .withRequired("programId", "externalCustomerId", "clientInstanceId", "clientLabel", "locale")
                // password: required when the customer is ACTIVE; refused (400) while PENDING_ACTIVATION.
                .withOptional("password"));
        routes.put("resendCustomerSession", post("/customer-sessions/resend").optionalKey()
                .withRequired("programId", "externalCustomerId", "clientInstanceId", "challengeId")
                .withOptional("locale"));
        routes.put("completeCustomerSession", post("/customer-sessions/complete").optionalKey()
                .withRequired("programId", "externalCustomerId", "clientInstanceId", "challengeId", "code")
                // newPassword: required on first activation (passwordSetupRequired in the start answer).
                .withOptional("newPassword", "locale"));
        routes.put("refreshCustomerSession", post("/customer-sessions/refresh").withRequired("refreshToken"));
        routes.put("revokeCustomerSession", route("DELETE", "/customer-sessions")
                .withQuery("programId", "externalCustomerId", "clientInstanceId", "reason"));
        ROUTES = Collections.unmodifiableMap(routes);

        Map<String, WalletRouteChecks> checks = new LinkedHashMap<>();
        WalletRouteChecks session = WalletRouteChecks.rules(CUSTOMER_SESSION_RULES);
        checks.put("startCustomerSession", session);
        checks.put("resendCustomerSession", session);
        checks.put("completeCustomerSession", session);
        checks.put("refreshCustomerSession", session);
        checks.put("revokeCustomerSession",
                session.withRequiredQuery("programId", "externalCustomerId", "clientInstanceId"));
        checks.put("getEarnOpportunities", WalletRouteChecks.NONE.withRequiredQuery("programId"));
        checks.put("validateReferralCode", WalletRouteChecks.NONE.withRequiredQuery("programId"));
        checks.put("listTopReferrers", WalletRouteChecks.NONE.withRequiredQuery("programId"));
        checks.put("listEndUserCoupons", WalletRouteChecks.NONE.withRequiredQuery("programId"));
        checks.put("listEndUserQuests", WalletRouteChecks.NONE.withRequiredQuery("programId"));
        checks.put("listMethodTopupBanks", WalletRouteChecks.NONE.withRequiredQuery("programId", "method"));
        CHECKS = Collections.unmodifiableMap(checks);
    }

    private WalletRoutes() {
    }

    /**
     * @param name a route name, e.g. {@code createEndUser}
     * @return the route
     * @throws IllegalArgumentException for an unknown name
     */
    public static Route route(String name) {
        Route route = ROUTES.get(name);
        if (route == null) {
            throw new IllegalArgumentException("Unknown wallet route " + name);
        }
        return route;
    }

    /**
     * @param name a route name
     * @return its extra checks ({@link WalletRouteChecks#NONE} when it has none)
     */
    public static WalletRouteChecks checks(String name) {
        return CHECKS.getOrDefault(name, WalletRouteChecks.NONE);
    }

    private static Route complete(String path) {
        return post(path).keyed().withRequired("endUserId", "operationId", "integrityHash", "nonce")
                .withOptional("otpCode", "trustedActionToken");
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
