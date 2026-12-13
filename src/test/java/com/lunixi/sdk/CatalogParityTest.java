package com.lunixi.sdk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.lunixi.sdk.bankconnect.BankConnectEvents;
import com.lunixi.sdk.bankconnect.BankConnectValues;
import com.lunixi.sdk.bankconnect.BankConnectionEvents;
import com.lunixi.sdk.bankconnect.BankPosEvents;
import com.lunixi.sdk.bankconnect.BankTransferEvents;
import com.lunixi.sdk.bankconnect.BankTransferRoutes;
import com.lunixi.sdk.fraud.FraudDecisionWarningValues;
import com.lunixi.sdk.fraud.FraudEvents;
import com.lunixi.sdk.fraud.HistoryImportValues;
import com.lunixi.sdk.fraud.NamedListValues;
import com.lunixi.sdk.fraud.UkClaimValues;
import com.lunixi.sdk.http.Route;
import com.lunixi.sdk.identity.IdentityAgentValues;
import com.lunixi.sdk.identity.IdentityRoutes;
import com.lunixi.sdk.insurance.InsuranceEvents;
import com.lunixi.sdk.insurance.InsuranceValues;
import com.lunixi.sdk.json.Json;
import com.lunixi.sdk.kyc.KycEvents;
import com.lunixi.sdk.kyc.KycRoutes;
import com.lunixi.sdk.kyc.KycValues;
import com.lunixi.sdk.marketplace.MarketplaceRoutes;
import com.lunixi.sdk.marketplace.MarketplaceValues;
import com.lunixi.sdk.payment.PaymentBankTransferEvents;
import com.lunixi.sdk.payment.PaymentBankTransferExceptionStatus;
import com.lunixi.sdk.payment.PaymentMethod;
import com.lunixi.sdk.payment.ProductCategory;
import com.lunixi.sdk.payment.SplitPaymentValues;
import com.lunixi.sdk.paymentlink.PaymentLinkValues;
import com.lunixi.sdk.sanction.SanctionRoutes;
import com.lunixi.sdk.sanction.SanctionValues;
import com.lunixi.sdk.subscription.SubscriptionEvents;
import com.lunixi.sdk.subscription.SubscriptionRoutes;
import com.lunixi.sdk.subscription.SubscriptionValues;
import com.lunixi.sdk.wallet.WalletPortalRoutes;
import com.lunixi.sdk.wallet.WalletRoutes;
import com.lunixi.sdk.wallet.WalletValues;

/**
 * Cross-SDK parity against the shared catalog at the repository root ({@code contracts/products/*.json}, written
 * from the Node and PHP SDKs). Every {@code required} operation of the products this SDK carries must be a public
 * method reachable from {@link LunixiClient} through its accessors ({@code paymentLinks.create} →
 * {@code client.paymentLinks().create(…)}). Names that differ on purpose come from
 * {@code contracts/sdk-names.json} ({@code "java"}) and {@link #LOCAL_NAMES}. The route tables ({@code WALLET_ROUTES},
 * {@code SANCTION_ROUTES}, {@code BANK_TRANSFER_ROUTES}, {@code SUBSCRIPTION_ROUTES}, {@code KYC_ROUTES},
 * {@code IDENTITY_ROUTES}, {@code MARKETPLACE_ROUTES}) are compared field by field, and the catalog's constant groups
 * name by name. Outside the monorepo (the public repository copy) the catalog is absent and the test is skipped.
 */
class CatalogParityTest {

    /** Products this SDK carries; the others are out of this check on purpose. */
    static final List<String> PRODUCTS = List.of("payments", "fraud", "payment-links", "reference", "wallet",
            "bank-connect", "sanction", "insurance", "subscriptions", "kyc", "identity", "marketplace");

    /**
     * Java names that differ from the catalog and are not yet in {@code contracts/sdk-names.json}: {@code void} is a
     * Java keyword. The shared file wins when it names the operation.
     */
    static final Map<String, String> LOCAL_NAMES = Map.of("subscriptions.invoices.void", "voidInvoice");

    static Path contracts;
    static Map<String, Object> javaNames;

    @BeforeAll
    @SuppressWarnings("unchecked")
    static void locate() throws IOException {
        Path dir = Path.of("").toAbsolutePath();
        for (int level = 0; level < 4 && dir != null && contracts == null; level++, dir = dir.getParent()) {
            if (Files.isDirectory(dir.resolve("contracts").resolve("products"))) {
                contracts = dir.resolve("contracts");
            }
        }
        javaNames = new LinkedHashMap<>(LOCAL_NAMES);
        if (contracts != null && Files.isRegularFile(contracts.resolve("sdk-names.json"))) {
            Object names = read(contracts.resolve("sdk-names.json")).get("java");
            if (names instanceof Map<?, ?> map) {
                javaNames.putAll((Map<String, Object>) map);
            }
        }
    }

    static Map<String, Object> read(Path file) throws IOException {
        return Json.parseObject(Files.readString(file, StandardCharsets.UTF_8));
    }

    @SuppressWarnings("unchecked")
    static Map<String, Map<String, Object>> section(String product, String name) throws IOException {
        Path file = contracts.resolve("products").resolve(product + ".json");
        assumeTrue(Files.isRegularFile(file), "catalog file missing: " + file);
        return (Map<String, Map<String, Object>>) read(file).get(name);
    }

    @Test
    void everyRequiredOperationIsAPublicMethod() throws IOException {
        assumeTrue(contracts != null, "contracts/products not found; outside the monorepo");
        List<String> missing = new ArrayList<>();
        int checked = 0;
        for (String product : PRODUCTS) {
            Map<String, Map<String, Object>> operations = section(product, "operations");
            assertFalse(operations == null || operations.isEmpty(), product + " has no operations");
            for (Map.Entry<String, Map<String, Object>> operation : operations.entrySet()) {
                if (!"required".equals(operation.getValue().get("status"))) {
                    continue;
                }
                String name = operation.getKey();
                if (javaNames.containsKey(name) && javaNames.get(name) == null) {
                    continue;
                }
                checked++;
                if (!resolves(name, (String) javaNames.get(name))) {
                    missing.add(name);
                }
            }
        }
        assertFalse(checked == 0, "no required operation was checked");
        assertEquals(List.of(), missing, "required catalog operations without a Java method");
    }

    /** {@code a.b.leaf}: {@code a()} and {@code b()} are accessors without arguments, {@code leaf} a public method. */
    static boolean resolves(String operation, String override) {
        String[] parts = operation.split("\\.");
        Class<?> type = LunixiClient.class;
        for (int i = 0; i < parts.length - 1; i++) {
            try {
                Method accessor = type.getMethod(parts[i]);
                if (Modifier.isStatic(accessor.getModifiers())) {
                    return false;
                }
                type = accessor.getReturnType();
            } catch (NoSuchMethodException noAccessor) {
                return false;
            }
        }
        String leaf = override != null ? override : parts[parts.length - 1];
        return Arrays.stream(type.getMethods())
                .anyMatch(method -> method.getName().equals(leaf) && !Modifier.isStatic(method.getModifiers())
                        && method.getDeclaringClass() != Object.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    void wireListsMatchTheCatalog() throws IOException {
        assumeTrue(contracts != null, "contracts/products not found; outside the monorepo");
        Map<String, Map<String, List<String>>> expected = new LinkedHashMap<>();
        expected.put("payments", Map.of(
                "METHOD_BLOCK_FIELDS", PaymentMethod.METHOD_BLOCK_FIELDS,
                "CARD_ONLY_FIELDS", PaymentMethod.CARD_ONLY_FIELDS,
                "DIRECT_METHOD_PAYMENT_FIELDS", PaymentMethod.DIRECT_METHOD_PAYMENT_FIELDS,
                "PAYMENT_ACTION_CONFIRM_FIELDS", PaymentMethod.PAYMENT_ACTION_CONFIRM_FIELDS,
                "LIST_SPLIT_PAYMENTS_FILTERS", SplitPaymentValues.LIST_SPLIT_PAYMENTS_FILTERS,
                "SPLIT_PAYMENT_FIELDS", SplitPaymentValues.SPLIT_PAYMENT_FIELDS,
                "BankTransferEvents.ALL", PaymentBankTransferEvents.ALL,
                "BankTransferException.STATUSES", PaymentBankTransferExceptionStatus.ALL,
                "ProductCategory.ALL", ProductCategory.ALL));
        expected.put("payment-links", Map.of(
                "PAYMENT_LINK_SPEC_FIELDS", PaymentLinkValues.PAYMENT_LINK_SPEC_FIELDS,
                "PAYMENT_LINK_IMMUTABLE_FIELDS", PaymentLinkValues.PAYMENT_LINK_IMMUTABLE_FIELDS,
                "PaymentLinkState.ALL", PaymentLinkValues.State.ALL,
                "PaymentLinkAttemptState.ALL", PaymentLinkValues.AttemptState.ALL,
                "PaymentLinkUsage.ALL", PaymentLinkValues.Usage.ALL,
                "PaymentLinkAmountMode.ALL", PaymentLinkValues.AmountMode.ALL,
                "PaymentLinkCustomField.TYPES", PaymentLinkValues.CustomFieldType.ALL));
        Map<String, List<String>> fraud = new LinkedHashMap<>();
        fraud.put("FRAUD_EVENT_TYPES", FraudEvents.all());
        fraud.put("UK_CLAIM_FIELDS", UkClaimValues.CLAIM_FIELDS);
        fraud.put("UK_CLAIM_PAYMENT_FIELDS", UkClaimValues.PAYMENT_FIELDS);
        fraud.put("UK_CLAIM_ROLES", UkClaimValues.ROLES);
        fraud.put("UK_CLAIM_PAYER_TYPES", UkClaimValues.PAYER_TYPES);
        fraud.put("UK_CLAIM_REPORTED_BY", UkClaimValues.REPORTED_BY);
        fraud.put("UK_CLAIM_SCAM_TYPES", UkClaimValues.SCAM_TYPES);
        fraud.put("UK_CLAIM_SCHEMES", UkClaimValues.SCHEMES);
        fraud.put("UK_CLAIM_DEADLINE_KINDS", UkClaimValues.DEADLINE_KINDS);
        fraud.put("NAMED_LIST_VALUE_KINDS", NamedListValues.VALUE_KINDS);
        fraud.put("NAMED_LIST_PERSONAL_DATA_KINDS", NamedListValues.PERSONAL_DATA_KINDS);
        fraud.put("NAMED_LIST_ITEM_VERDICTS", NamedListValues.ITEM_VERDICTS);
        fraud.put("NAMED_LIST_ITEM_REASONS", NamedListValues.ITEM_REASONS);
        fraud.put("NAMED_LIST_SCOPES", NamedListValues.SCOPES);
        fraud.put("NAMED_LIST_STATUSES", NamedListValues.STATUSES);
        fraud.put("NAMED_LIST_CREATE_FIELDS", NamedListValues.CREATE_FIELDS);
        fraud.put("NAMED_LIST_UPDATE_FIELDS", NamedListValues.UPDATE_FIELDS);
        fraud.put("NAMED_LIST_ITEM_FIELDS", NamedListValues.ITEM_FIELDS);
        fraud.put("NAMED_LIST_REMOVE_FIELDS", NamedListValues.REMOVE_FIELDS);
        fraud.put("HISTORY_IMPORT_KINDS", HistoryImportValues.KINDS);
        fraud.put("HISTORY_IMPORT_STATUSES", HistoryImportValues.STATUSES);
        fraud.put("HISTORY_IMPORT_LABEL_OUTCOMES", HistoryImportValues.LABEL_OUTCOMES);
        fraud.put("HISTORY_IMPORT_LIST_TYPES", HistoryImportValues.LIST_TYPES);
        fraud.put("HISTORY_IMPORT_CREATE_FIELDS", HistoryImportValues.CREATE_FIELDS);
        fraud.put("HISTORY_IMPORT_LABEL_FIELDS", HistoryImportValues.LABEL_FIELDS);
        fraud.put("HISTORY_IMPORT_LIST_ENTRY_FIELDS", HistoryImportValues.LIST_ENTRY_FIELDS);
        fraud.put("HISTORY_IMPORT_CUSTOMER_PROFILE_FIELDS", HistoryImportValues.CUSTOMER_PROFILE_FIELDS);
        fraud.put("FRAUD_DECISION_WARNING_CODES", FraudDecisionWarningValues.CODES);
        fraud.put("FRAUD_DECISION_WARNING_AFFECTS", FraudDecisionWarningValues.AFFECTS);
        expected.put("fraud", fraud);
        Map<String, List<String>> wallet = new LinkedHashMap<>();
        wallet.put("WALLET_AMOUNT_FIELDS", WalletRoutes.AMOUNT_FIELDS);
        wallet.put("WalletAccountType.ALL", WalletValues.AccountType.ALL);
        wallet.put("WalletEndUserStatus.ALL", WalletValues.EndUserStatus.ALL);
        wallet.put("WalletKycLevel.ALL", WalletValues.KycLevel.ALL);
        wallet.put("WalletOtpChannel.ALL", WalletValues.OtpChannel.ALL);
        wallet.put("WalletQrType.ALL", WalletValues.QrType.ALL);
        wallet.put("WalletQrImageFormat.ALL", WalletValues.QrImageFormat.ALL);
        wallet.put("WalletBulkTargetType.ALL", WalletValues.BulkTargetType.ALL);
        wallet.put("WalletCorporateAccountStatus.ALL", WalletValues.CorporateAccountStatus.ALL);
        wallet.put("WalletFeeOperationType.ALL", WalletValues.FeeOperationType.ALL);
        wallet.put("WalletOperationType.ALL", WalletValues.OperationType.ALL);
        wallet.put("WalletFeeResultKind.ALL", WalletValues.FeeResultKind.ALL);
        wallet.put("WalletFeeReason.ALL", WalletValues.FeeReason.ALL);
        wallet.put("WalletFeeRail.ALL", WalletValues.FeeRail.ALL);
        wallet.put("WalletFeeRecipientType.ALL", WalletValues.FeeRecipientType.ALL);
        wallet.put("WalletFeeSpendRegion.ALL", WalletValues.FeeSpendRegion.ALL);
        wallet.put("WalletFeeCardEntryMode.ALL", WalletValues.FeeCardEntryMode.ALL);
        wallet.put("WalletFeeClamp.ALL", WalletValues.FeeClamp.ALL);
        wallet.put("WalletFeeAllowanceUnit.ALL", WalletValues.FeeAllowanceUnit.ALL);
        wallet.put("WalletFeeAllowancePeriod.ALL", WalletValues.FeeAllowancePeriod.ALL);
        wallet.put("WalletInitiationChannel.ALL", WalletValues.InitiationChannel.ALL);
        wallet.put("WalletCardFeeStatus.ALL", WalletValues.CardFeeStatus.ALL);
        wallet.put("WALLET_BULK_INSUFFICIENT_FUNDS_DETAIL_FIELDS", WalletValues.BULK_INSUFFICIENT_FUNDS_DETAIL_FIELDS);
        wallet.put("WALLET_CUSTOMER_PASSWORD_POLICY_CODES", WalletValues.CUSTOMER_PASSWORD_POLICY_CODES);
        wallet.put("WALLET_CUSTOMER_CONTACT_FIELDS", WalletValues.CUSTOMER_CONTACT_FIELDS);
        wallet.put("WALLET_PORTAL_AMOUNT_FIELDS", WalletPortalRoutes.AMOUNT_FIELDS);
        expected.put("wallet", wallet);
        Map<String, List<String>> bank = new LinkedHashMap<>();
        BankConnectValues.FILTERS.forEach((route, filters) -> bank.put("BANK_CONNECT_FILTERS." + route, filters));
        bank.put("BANK_CONNECT_EVENT_TYPES", BankConnectEvents.ALL);
        bank.put("BANK_TRANSFER_EVENT_TYPES", BankTransferEvents.ALL);
        bank.put("BankConnectionStatus.ALL", BankConnectValues.ConnectionStatus.ALL);
        bank.put("BankAccountStatus.ALL", BankConnectValues.AccountStatus.ALL);
        bank.put("BankTransactionDirection.ALL", BankConnectValues.TransactionDirection.ALL);
        bank.put("BankTransactionType.ALL", BankConnectValues.TransactionType.ALL);
        bank.put("BankAvailability.ALL", BankConnectValues.Availability.ALL);
        bank.put("BankCapability.ALL", BankConnectValues.Capability.ALL);
        bank.put("BankSyncStatus.ALL", BankConnectValues.SyncStatus.ALL);
        bank.put("BankTransferStatus.ALL", BankConnectValues.TransferStatus.ALL);
        bank.put("BankTransferRail.ALL", BankConnectValues.TransferRail.ALL);
        bank.put("BankTransferInitiatedVia.ALL", BankConnectValues.TransferInitiatedVia.ALL);
        bank.put("BankFxOrderStatus.ALL", BankConnectValues.FxOrderStatus.ALL);
        bank.put("BankFxRequestedSide.ALL", BankConnectValues.FxRequestedSide.ALL);
        bank.put("BankTransferArrival.ALL", BankConnectValues.TransferArrival.ALL);
        bank.put("BankFastStatus.ALL", BankConnectValues.FastStatus.ALL);
        bank.put("BankTransferPreviewNote.ALL", BankConnectValues.TransferPreviewNote.ALL);
        bank.put("BANK_TRANSFER_RECEIVER_FIELDS", BankTransferRoutes.RECEIVER_FIELDS);
        bank.put("BankTransferRoutes.RECEIVER_FIELDS", BankTransferRoutes.RECEIVER_FIELDS);
        BankConnectValues.POS_FILTERS.forEach((route, filters) -> bank.put("BANK_POS_FILTERS." + route, filters));
        bank.put("BANK_POS_EVENT_TYPES", BankPosEvents.ALL);
        bank.put("BankPosEvents.ALL", BankPosEvents.ALL);
        bank.put("BankPosTransactionType.ALL", BankConnectValues.PosTransactionType.ALL);
        bank.put("BankPosRecordStatus.ALL", BankConnectValues.PosRecordStatus.ALL);
        bank.put("BankProviderKind.ALL", BankConnectValues.ProviderKind.ALL);
        bank.put("BankOnboardingMode.ALL", BankConnectValues.OnboardingMode.ALL);
        bank.put("BankCapabilityStatus.ALL", BankConnectValues.CapabilityStatus.ALL);
        bank.put("BankCapabilityStatusReason.ALL", BankConnectValues.CapabilityStatusReason.ALL);
        bank.put("BANK_CONNECTION_EVENT_TYPES", BankConnectionEvents.ALL);
        bank.put("BankConnectionEvents.ALL", BankConnectionEvents.ALL);
        expected.put("bank-connect", bank);
        Map<String, List<String>> sanction = new LinkedHashMap<>();
        SanctionRoutes.VALUE_SETS.forEach((field, values) -> sanction.put("SANCTION_VALUE_SETS." + field, values));
        sanction.put("RiskDomain.ALL", SanctionValues.RiskDomain.ALL);
        sanction.put("ScreenMode.ALL", SanctionValues.ScreenMode.ALL);
        sanction.put("WalletScreenMode.ALL", SanctionValues.WalletScreenMode.ALL);
        sanction.put("SubjectType.ALL", SanctionValues.SubjectType.ALL);
        sanction.put("CoverageStatus.ALL", SanctionValues.CoverageStatus.ALL);
        sanction.put("HitType.ALL", SanctionValues.HitType.ALL);
        expected.put("sanction", sanction);
        Map<String, List<String>> insurance = new LinkedHashMap<>();
        insurance.put("INSURANCE_QUOTE_FIELDS", InsuranceValues.QUOTE_FIELDS);
        insurance.put("INSURANCE_LEAD_FIELDS", InsuranceValues.LEAD_FIELDS);
        insurance.put("INSURANCE_PRODUCT_SEARCH_FIELDS", InsuranceValues.PRODUCT_SEARCH_FIELDS);
        insurance.put("INSURANCE_ORDER_FIELDS", InsuranceValues.ORDER_FIELDS);
        insurance.put("INSURANCE_CONSENT_FIELDS", InsuranceValues.CONSENT_FIELDS);
        insurance.put("INSURANCE_EXTERNAL_PAYMENT_FIELDS", InsuranceValues.EXTERNAL_PAYMENT_FIELDS);
        insurance.put("INSURANCE_EXTERNAL_REFUND_FIELDS", InsuranceValues.EXTERNAL_REFUND_FIELDS);
        InsuranceValues.FILTERS.forEach((route, filters) -> insurance.put("INSURANCE_FILTERS." + route, filters));
        insurance.put("INSURANCE_EVENT_TYPES", InsuranceEvents.ALL);
        insurance.put("InsuranceEvents.ORDER_EVENTS", InsuranceEvents.ORDER_EVENTS);
        insurance.put("InsuranceEvents.LEAD_EVENTS", InsuranceEvents.LEAD_EVENTS);
        insurance.put("InsurancePremiumCollectedBy.ALL", InsuranceValues.PremiumCollectedBy.ALL);
        insurance.put("InsuranceQuoteStatus.ALL", InsuranceValues.QuoteStatus.ALL);
        insurance.put("InsuranceOrderStatus.ALL", InsuranceValues.OrderStatus.ALL);
        insurance.put("InsuranceCollectionStatus.ALL", InsuranceValues.CollectionStatus.ALL);
        insurance.put("InsurancePolicyStatus.ALL", InsuranceValues.PolicyStatus.ALL);
        insurance.put("InsuranceRefundStatus.ALL", InsuranceValues.RefundStatus.ALL);
        insurance.put("InsuranceDocumentStatus.ALL", InsuranceValues.DocumentStatus.ALL);
        insurance.put("InsurancePaymentMode.ALL", InsuranceValues.PaymentMode.ALL);
        insurance.put("InsuranceOrderSurface.ALL", InsuranceValues.OrderSurface.ALL);
        insurance.put("InsuranceLeadStatus.ALL", InsuranceValues.LeadStatus.ALL);
        insurance.put("InsuranceReferenceKind.ALL", InsuranceValues.ReferenceKind.ALL);
        expected.put("insurance", insurance);
        Map<String, List<String>> subscriptions = new LinkedHashMap<>();
        subscriptions.put("SUBSCRIPTION_ACTIVE_STATES", SubscriptionValues.Status.ACTIVE_STATES);
        subscriptions.put("SUBSCRIPTION_TERMINAL_STATES", SubscriptionValues.Status.TERMINAL_STATES);
        subscriptions.put("SubscriptionStatus.ACTIVE_STATES", SubscriptionValues.Status.ACTIVE_STATES);
        subscriptions.put("SubscriptionStatus.TERMINAL_STATES", SubscriptionValues.Status.TERMINAL_STATES);
        subscriptions.put("SUBSCRIPTION_BILLING_RULE_FIELDS", SubscriptionRoutes.BILLING_RULE_FIELDS);
        subscriptions.put("SUBSCRIPTION_EVENT_TYPES", SubscriptionEvents.ALL);
        subscriptions.put("CollectionMethod.ALL", SubscriptionValues.CollectionMethod.ALL);
        subscriptions.put("SUBSCRIPTION_ROUTING_FIELDS", SubscriptionRoutes.ROUTING_FIELDS);
        subscriptions.put("SUBSCRIPTION_ROUTING_BLOCK_FIELDS", SubscriptionRoutes.ROUTING_BLOCK_FIELDS);
        subscriptions.put("SUBSCRIPTION_ROUTING_PIN_BLOCKED_FIELDS", SubscriptionRoutes.ROUTING_PIN_BLOCKED_FIELDS);
        subscriptions.put("SubscriptionRouting.FIELDS", SubscriptionRoutes.ROUTING_FIELDS);
        subscriptions.put("SubscriptionRouting.BLOCK_FIELDS", SubscriptionRoutes.ROUTING_BLOCK_FIELDS);
        subscriptions.put("SubscriptionRoutingPinBlocked.FIELDS", SubscriptionRoutes.ROUTING_PIN_BLOCKED_FIELDS);
        expected.put("subscriptions", subscriptions);
        Map<String, List<String>> kyc = new LinkedHashMap<>();
        kyc.put("KYC_EVENT_TYPES", KycEvents.ALL);
        kyc.put("KYC_SESSION_TERMINAL_STATES", KycValues.SessionStatus.TERMINAL_STATES);
        kyc.put("SessionStatus.TERMINAL_STATES", KycValues.SessionStatus.TERMINAL_STATES);
        kyc.put("SessionType.ALL", KycValues.SessionType.ALL);
        kyc.put("EvidencePurpose.ALL", KycValues.EvidencePurpose.ALL);
        kyc.put("AchievedAssurance.DOMAINS", KycValues.AssuranceDomain.ALL);
        expected.put("kyc", kyc);
        Map<String, List<String>> identity = new LinkedHashMap<>();
        identity.put("IDENTITY_ANALYZE_FIELDS", IdentityRoutes.ANALYZE_FIELDS);
        identity.put("IDENTITY_AGENT_VERIFY_FIELDS", IdentityRoutes.AGENT_VERIFY_FIELDS);
        identity.put("IDENTITY_AGENT_MANDATE_CREATE_FIELDS", IdentityRoutes.AGENT_MANDATE_CREATE_FIELDS);
        identity.put("IDENTITY_AGENT_SURFACES", IdentityAgentValues.SURFACES);
        identity.put("IDENTITY_AGENT_PRODUCT_CONTEXTS", IdentityAgentValues.PRODUCT_CONTEXTS);
        identity.put("IDENTITY_AGENT_CLASSIFICATIONS", IdentityAgentValues.CLASSIFICATIONS);
        identity.put("IDENTITY_AGENT_MANDATE_EVIDENCE_STATUSES", IdentityAgentValues.MANDATE_EVIDENCE_STATUSES);
        identity.put("IDENTITY_AGENT_MANDATE_STATUSES", IdentityAgentValues.MANDATE_STATUSES);
        identity.put("IDENTITY_AGENT_MANDATE_REASON_CODES", IdentityAgentValues.MANDATE_REASON_CODES);
        identity.put("IDENTITY_AGENT_CONSUMPTION_SKIP_REASONS", IdentityAgentValues.CONSUMPTION_SKIP_REASONS);
        identity.put("IDENTITY_AGENT_ACTION_FAMILIES", IdentityAgentValues.ACTION_FAMILIES);
        identity.put("IDENTITY_AGENT_ACTIONS", IdentityAgentValues.ACTIONS);
        identity.put("IDENTITY_AGENT_ACTION_NATURES", IdentityAgentValues.ACTION_NATURES);
        identity.put("IDENTITY_AGENT_ACTION_LIMIT_FORMS", IdentityAgentValues.ACTION_LIMIT_FORMS);
        identity.put("IDENTITY_AGENT_ACTION_RISKS", IdentityAgentValues.ACTION_RISKS);
        identity.put("IDENTITY_AGENT_RESERVATION_OUTCOMES", IdentityAgentValues.RESERVATION_OUTCOMES);
        identity.put("IDENTITY_AGENT_RESERVATION_STATUSES", IdentityAgentValues.RESERVATION_STATUSES);
        identity.put("IDENTITY_AGENT_VERIFY_CONTEXT_FIELDS", IdentityRoutes.AGENT_VERIFY_CONTEXT_FIELDS);
        identity.put("IDENTITY_AGENT_RESERVATION_COMMIT_FIELDS", IdentityRoutes.AGENT_RESERVATION_COMMIT_FIELDS);
        identity.put("IDENTITY_AGENT_RESERVATION_RELEASE_FIELDS", IdentityRoutes.AGENT_RESERVATION_RELEASE_FIELDS);
        identity.put("IDENTITY_AGENT_RESERVATION_CONFIRM_FIELDS", IdentityRoutes.AGENT_RESERVATION_CONFIRM_FIELDS);
        identity.put("IDENTITY_AGENT_RESERVATION_CHALLENGE_FIELDS", IdentityRoutes.AGENT_RESERVATION_CHALLENGE_FIELDS);
        identity.put("IDENTITY_AGENT_MANDATE_INTEGRITY_FIELDS", IdentityRoutes.AGENT_MANDATE_INTEGRITY_FIELDS);
        identity.put("IDENTITY_AGENT_MANDATE_ACTION_FIELDS", IdentityRoutes.AGENT_MANDATE_ACTION_FIELDS);
        identity.put("IDENTITY_AGENT_CONFIRMATION_CONTEXT_FIELDS", IdentityRoutes.AGENT_CONFIRMATION_CONTEXT_FIELDS);
        identity.put("IDENTITY_AGENT_CONFIRMATION_STATEMENT_FIELDS",
                IdentityRoutes.AGENT_CONFIRMATION_STATEMENT_FIELDS);
        identity.put("IDENTITY_AGENT_CONFIRMATION_FIELDS", IdentityRoutes.AGENT_CONFIRMATION_FIELDS);
        identity.put("IDENTITY_AGENT_CONFIRMATION_KEY_REGISTER_FIELDS",
                IdentityRoutes.AGENT_CONFIRMATION_KEY_REGISTER_FIELDS);
        identity.put("IDENTITY_AGENT_CONFIRMATION_KEY_PUBLIC_KEY_FIELDS",
                IdentityRoutes.AGENT_CONFIRMATION_KEY_PUBLIC_KEY_FIELDS);
        identity.put("IDENTITY_AGENT_HTTP_SIGNATURE_FIELDS", IdentityRoutes.AGENT_HTTP_SIGNATURE_FIELDS);
        identity.put("IDENTITY_AGENT_RECOMMENDATION_DECISIONS", IdentityAgentValues.RECOMMENDATION_DECISIONS);
        identity.put("IDENTITY_AGENT_POLICY_PRESETS", IdentityAgentValues.POLICY_PRESETS);
        identity.put("IDENTITY_AGENT_RECOMMENDATION_REASON_CODES", IdentityAgentValues.RECOMMENDATION_REASON_CODES);
        identity.put("IDENTITY_AGENT_SESSION_OPEN_FIELDS", IdentityRoutes.AGENT_SESSION_OPEN_FIELDS);
        identity.put("IDENTITY_AGENT_SESSION_OPEN_CONTEXT_FIELDS", IdentityRoutes.AGENT_SESSION_OPEN_CONTEXT_FIELDS);
        identity.put("IDENTITY_AGENT_SESSION_INTROSPECT_FIELDS", IdentityRoutes.AGENT_SESSION_INTROSPECT_FIELDS);
        identity.put("IDENTITY_AGENT_SESSION_REFRESH_FIELDS", IdentityRoutes.AGENT_SESSION_REFRESH_FIELDS);
        identity.put("IDENTITY_AGENT_SESSION_END_FIELDS", IdentityRoutes.AGENT_SESSION_END_FIELDS);
        identity.put("IDENTITY_AGENT_SESSION_STATUSES", IdentityAgentValues.SESSION_STATUSES);
        identity.put("IDENTITY_AGENT_SESSION_LOOKUP_STATUSES", IdentityAgentValues.SESSION_LOOKUP_STATUSES);
        identity.put("IDENTITY_AGENT_SESSION_END_REASONS", IdentityAgentValues.SESSION_END_REASONS);
        identity.put("IDENTITY_AGENT_SESSION_REQUESTED_END_REASONS",
                IdentityAgentValues.SESSION_REQUESTED_END_REASONS);
        identity.put("IDENTITY_AGENT_SESSION_BINDINGS", IdentityAgentValues.SESSION_BINDINGS);
        identity.put("IDENTITY_AGENT_CONFIRMATION_REASON_CODES", IdentityAgentValues.CONFIRMATION_REASON_CODES);
        identity.put("IDENTITY_AGENT_CONFIRMATION_ALGORITHMS", IdentityAgentValues.CONFIRMATION_ALGORITHMS);
        identity.put("IDENTITY_AGENT_CONFIRMATION_KEY_STATUSES", IdentityAgentValues.CONFIRMATION_KEY_STATUSES);
        identity.put("IDENTITY_AGENT_CONTENT_DIGEST_ALGORITHMS", IdentityAgentValues.CONTENT_DIGEST_ALGORITHMS);
        identity.put("IDENTITY_AGENT_CONTENT_DIGEST_REASON_CODES", IdentityAgentValues.CONTENT_DIGEST_REASON_CODES);
        identity.put("IDENTITY_AGENT_VERIFY_INCLUDE_VALUES", IdentityAgentValues.VERIFY_INCLUDE_VALUES);
        identity.put("IDENTITY_AGENT_TRUST_PUBLISHER_STATES", IdentityAgentValues.TRUST_PUBLISHER_STATES);
        identity.put("IDENTITY_AGENT_REVOKE_ALL_FIELDS", IdentityRoutes.AGENT_REVOKE_ALL_FIELDS);
        identity.put("IDENTITY_AGENT_MANDATE_SEARCH_FIELDS", IdentityRoutes.AGENT_MANDATE_SEARCH_FIELDS);
        identity.put("IDENTITY_AGENT_REVOKE_ALL_SELECTORS", IdentityAgentValues.REVOKE_ALL_SELECTORS);
        identity.put("IDENTITY_AGENT_MANDATE_DELEGATION_FIELDS", IdentityRoutes.AGENT_MANDATE_DELEGATION_FIELDS);
        identity.put("IDENTITY_AGENT_DELEGATION_CREATE_FIELDS",
                IdentityRoutes.AGENT_DELEGATION_CREATE_FIELDS);
        identity.put("IDENTITY_AGENT_DELEGATION_REFUSAL_REASONS", IdentityAgentValues.DELEGATION_REFUSAL_REASONS);
        identity.put("IDENTITY_AGENT_EMERGENCY_STOP_FIELDS", IdentityRoutes.AGENT_EMERGENCY_STOP_FIELDS);
        identity.put("IDENTITY_AGENT_ENDPOINT_DOMAIN_FIELDS", IdentityRoutes.AGENT_ENDPOINT_DOMAIN_FIELDS);
        identity.put("IDENTITY_AGENT_ENDPOINT_DOMAIN_REJECTIONS", IdentityAgentValues.ENDPOINT_DOMAIN_REJECTIONS);
        identity.put("IDENTITY_AGENT_PUBLISHER_DIRECTORY_STATUSES", IdentityAgentValues.PUBLISHER_DIRECTORY_STATUSES);
        identity.put("IDENTITY_AGENT_RESERVATION_RELEASE_REASONS", IdentityAgentValues.RESERVATION_RELEASE_REASONS);
        identity.put("IDENTITY_AGENT_TRUST_FIELDS", IdentityRoutes.AGENT_TRUST_FIELDS);
        identity.put("IDENTITY_AGENT_TRUST_SESSION_STATUSES", IdentityAgentValues.TRUST_SESSION_STATUSES);
        identity.put("IDENTITY_AGENT_HISTORY_FIELDS", IdentityRoutes.AGENT_HISTORY_FIELDS);
        identity.put("IDENTITY_AGENT_ISSUER_HISTORY_FIELDS", IdentityRoutes.AGENT_ISSUER_HISTORY_FIELDS);
        identity.put("IDENTITY_AGENT_MANDATE_LIMITS_FIELDS", IdentityRoutes.AGENT_MANDATE_LIMITS_FIELDS);
        identity.put("IDENTITY_AGENT_MANDATE_CHAIN_LINK_FIELDS", IdentityRoutes.AGENT_MANDATE_CHAIN_LINK_FIELDS);
        identity.put("IDENTITY_AGENT_REVOKE_ALL_RESULT_FIELDS", IdentityRoutes.AGENT_REVOKE_ALL_RESULT_FIELDS);
        identity.put("IDENTITY_AGENT_PUBLISHER_DIRECTORY_ENTRY_FIELDS",
                IdentityRoutes.AGENT_PUBLISHER_DIRECTORY_ENTRY_FIELDS);
        expected.put("identity", identity);
        expected.put("marketplace", Map.of(
                "MARKETPLACE_SELLER_FIELDS", MarketplaceRoutes.SELLER_FIELDS,
                "MARKETPLACE_CHARGE_REQUIRED_FIELDS", MarketplaceRoutes.CHARGE_REQUIRED_FIELDS));
        int compared = 0;
        for (Map.Entry<String, Map<String, List<String>>> product : expected.entrySet()) {
            Map<String, Map<String, Object>> groups = section(product.getKey(), "groups");
            for (Map.Entry<String, List<String>> list : product.getValue().entrySet()) {
                Map<String, Object> group = groups.get(list.getKey());
                if (group == null) {
                    continue;
                }
                assertEquals((List<String>) group.get("values"), list.getValue(),
                        product.getKey() + " " + list.getKey());
                compared++;
            }
        }
        assertFalse(compared == 0, "no catalog list was compared");
    }

    @Test
    @SuppressWarnings("unchecked")
    void patternsMatchTheCatalog() throws IOException {
        assumeTrue(contracts != null, "contracts/products not found; outside the monorepo");
        Map<String, Map<String, String>> expected = new LinkedHashMap<>();
        Map<String, String> walletPatterns = new LinkedHashMap<>();
        walletPatterns.put("AMOUNT_PATTERN", WalletRoutes.AMOUNT_PATTERN.pattern());
        walletPatterns.put("UUID_PATTERN", WalletRoutes.UUID_PATTERN.pattern());
        walletPatterns.put("WALLET_CLIENT_INSTANCE_ID_PATTERN", WalletRoutes.CLIENT_INSTANCE_ID_PATTERN.pattern());
        walletPatterns.put("WALLET_CLIENT_LABEL_PATTERN", WalletRoutes.CLIENT_LABEL_PATTERN.pattern());
        walletPatterns.put("WALLET_LOCALE_PATTERN", WalletRoutes.LOCALE_PATTERN.pattern());
        walletPatterns.put("WALLET_SESSION_CODE_PATTERN", WalletRoutes.SESSION_CODE_PATTERN.pattern());
        walletPatterns.put("WALLET_PORTAL_ACTION_KEY_PATTERN", WalletPortalRoutes.ACTION_KEY_PATTERN.pattern());
        walletPatterns.put("WALLET_PORTAL_ACTION_CODE_PATTERN", WalletPortalRoutes.ACTION_CODE_PATTERN.pattern());
        walletPatterns.put("WALLET_PORTAL_PHONE_VERIFICATION_KEY_PATTERN",
                WalletPortalRoutes.PHONE_VERIFICATION_KEY_PATTERN.pattern());
        expected.put("wallet", walletPatterns);
        expected.put("bank-connect", Map.of(
                "BANK_TRANSFER_IDEMPOTENCY_KEY_PATTERN", BankTransferRoutes.IDEMPOTENCY_KEY_PATTERN.pattern(),
                "BANK_TRANSFER_PAYMENT_PURPOSE_PATTERN", BankTransferRoutes.PAYMENT_PURPOSE_PATTERN.pattern(),
                "BANK_POS_CARD_BRAND_PATTERN", BankConnectValues.POS_CARD_BRAND_PATTERN.pattern()));
        expected.put("insurance", Map.of(
                "INSURANCE_IDEMPOTENCY_KEY_PATTERN", InsuranceValues.IDEMPOTENCY_KEY_PATTERN.pattern()));
        expected.put("fraud", Map.of("HISTORY_IMPORT_TIMESTAMP_PATTERN", HistoryImportValues.TIMESTAMP_PATTERN));
        int compared = 0;
        for (Map.Entry<String, Map<String, String>> product : expected.entrySet()) {
            Map<String, Map<String, Object>> groups = section(product.getKey(), "groups");
            for (Map.Entry<String, String> pattern : product.getValue().entrySet()) {
                Map<String, Object> group = groups.get(pattern.getKey());
                if (group == null) {
                    continue;
                }
                assertEquals(((Map<String, Object>) group.get("values")).get("$pattern"), pattern.getValue(),
                        product.getKey() + " " + pattern.getKey());
                compared++;
            }
        }
        assertFalse(compared == 0, "no catalog pattern was compared");
    }

    /**
     * Each route table matches the catalog's {@code routes} group row for row: the same route names, and per route
     * the method, the path, the key rule, the signing, screening, binary, free-body, optional-body and any-query
     * flags, and the body / query field lists in order.
     */
    @Test
    void routeTablesMatchTheCatalog() throws IOException {
        assumeTrue(contracts != null, "contracts/products not found; outside the monorepo");
        assertRoutes("wallet", "WALLET_ROUTES", WalletRoutes.ROUTES);
        assertRoutes("sanction", "SANCTION_ROUTES", SanctionRoutes.ROUTES);
        assertRoutes("bank-connect", "BANK_TRANSFER_ROUTES", BankTransferRoutes.ROUTES);
        assertRoutes("subscriptions", "SUBSCRIPTION_ROUTES", SubscriptionRoutes.ROUTES);
        assertRoutes("kyc", "KYC_ROUTES", KycRoutes.ROUTES);
        assertRoutes("identity", "IDENTITY_ROUTES", IdentityRoutes.ROUTES);
        assertRoutes("marketplace", "MARKETPLACE_ROUTES", MarketplaceRoutes.ROUTES);
        // Last: skipped (assumption) while the catalog does not carry the portal table yet.
        assertRoutes("wallet", "WALLET_PORTAL_ROUTES", WalletPortalRoutes.ROUTES);
    }

    /**
     * Each constant group of the catalog ({@code kind: enum}, written from the Node SDK) is a Java constants class
     * with the same names and values: {@code SubscriptionStatus.PAST_DUE} → {@code SubscriptionValues.Status.PAST_DUE}.
     */
    @Test
    @SuppressWarnings("unchecked")
    void constantGroupsMatchTheCatalog() throws IOException, ReflectiveOperationException {
        assumeTrue(contracts != null, "contracts/products not found; outside the monorepo");
        Map<String, Map<String, Class<?>>> expected = new LinkedHashMap<>();
        Map<String, Class<?>> subscriptions = new LinkedHashMap<>();
        subscriptions.put("SubscriptionStatus", SubscriptionValues.Status.class);
        subscriptions.put("SubscriptionInvoiceStatus", SubscriptionValues.InvoiceStatus.class);
        subscriptions.put("SubscriptionCollectionMethod", SubscriptionValues.CollectionMethod.class);
        subscriptions.put("SubscriptionBillingFrequency", SubscriptionValues.BillingFrequency.class);
        subscriptions.put("SubscriptionCardVerificationMode", SubscriptionValues.CardVerificationMode.class);
        subscriptions.put("SubscriptionPlanChangeBehavior", SubscriptionValues.PlanChangeBehavior.class);
        subscriptions.put("SubscriptionPortalSdkMode", SubscriptionValues.PortalSdkMode.class);
        subscriptions.put("SubscriptionEvents", SubscriptionEvents.class);
        expected.put("subscriptions", subscriptions);
        Map<String, Class<?>> kyc = new LinkedHashMap<>();
        kyc.put("KycSessionType", KycValues.SessionType.class);
        kyc.put("KycSessionStatus", KycValues.SessionStatus.class);
        kyc.put("KycEvidencePurpose", KycValues.EvidencePurpose.class);
        kyc.put("KycAssuranceLevel", KycValues.AssuranceLevel.class);
        kyc.put("KycAssuranceDomain", KycValues.AssuranceDomain.class);
        kyc.put("KycEvents", KycEvents.class);
        expected.put("kyc", kyc);
        Map<String, Class<?>> marketplace = new LinkedHashMap<>();
        marketplace.put("MarketplaceDealerStatus", MarketplaceValues.DealerStatus.class);
        marketplace.put("MarketplaceDealerType", MarketplaceValues.DealerType.class);
        marketplace.put("MarketplaceMultiSellerPolicy", MarketplaceValues.MultiSellerPolicy.class);
        expected.put("marketplace", marketplace);
        expected.put("identity", Map.of("IdentityAgentErrorCode", IdentityAgentValues.ErrorCode.class));
        Map<String, Class<?>> bank = new LinkedHashMap<>();
        bank.put("BankCapability", BankConnectValues.Capability.class);
        bank.put("BankTransferArrival", BankConnectValues.TransferArrival.class);
        bank.put("BankFastStatus", BankConnectValues.FastStatus.class);
        bank.put("BankTransferPreviewNote", BankConnectValues.TransferPreviewNote.class);
        bank.put("BankPosTransactionType", BankConnectValues.PosTransactionType.class);
        bank.put("BankPosChannel", BankConnectValues.PosChannel.class);
        bank.put("BankPosTransactionSource", BankConnectValues.PosTransactionSource.class);
        bank.put("BankPosRecordStatus", BankConnectValues.PosRecordStatus.class);
        bank.put("BankPosDayStatus", BankConnectValues.PosDayStatus.class);
        bank.put("BankProviderKind", BankConnectValues.ProviderKind.class);
        bank.put("BankOnboardingMode", BankConnectValues.OnboardingMode.class);
        bank.put("BankCapabilityStatus", BankConnectValues.CapabilityStatus.class);
        bank.put("BankCapabilityStatusReason", BankConnectValues.CapabilityStatusReason.class);
        expected.put("bank-connect", bank);
        // Compared once the catalog carries them; until then they are skipped without aborting the other groups.
        Set<String> pending = Set.of("BankProviderKind", "BankOnboardingMode", "BankCapabilityStatus",
                "BankCapabilityStatusReason");
        int compared = 0;
        for (Map.Entry<String, Map<String, Class<?>>> product : expected.entrySet()) {
            Map<String, Map<String, Object>> groups = section(product.getKey(), "groups");
            for (Map.Entry<String, Class<?>> constants : product.getValue().entrySet()) {
                Map<String, Object> group = groups.get(constants.getKey());
                if (group == null && pending.contains(constants.getKey())) {
                    continue;
                }
                assumeTrue(group != null, product.getKey() + " has no " + constants.getKey() + " group");
                Map<String, Object> values = (Map<String, Object>) group.get("values");
                for (Map.Entry<String, Object> value : values.entrySet()) {
                    assertEquals(value.getValue(), constants.getValue().getField(value.getKey()).get(null),
                            product.getKey() + " " + constants.getKey() + "." + value.getKey());
                }
                Object all = constants.getValue().getField("ALL").get(null);
                assertEquals(List.copyOf(values.values()), all, product.getKey() + " " + constants.getKey() + " ALL");
                compared++;
            }
        }
        assertEquals("https://portal.lunixi.com", SubscriptionValues.PORTAL_HOSTED_BASE);
        assertEquals(((Map<String, Object>) section("subscriptions", "groups").get("PortalLink").get("values"))
                .get("DEFAULT_HOSTED_BASE"), SubscriptionValues.PORTAL_HOSTED_BASE);
        assertEquals(((Map<String, Object>) section("marketplace", "groups").get("DealerOnboardingLink")
                .get("values")).get("DEFAULT_HOSTED_BASE"), MarketplaceValues.DEALER_ONBOARDING_HOSTED_BASE);
        assertFalse(compared == 0, "no catalog constant group was compared");
    }

    /**
     * The wallet customer session value sets ({@code WalletCustomerSessionErrorCode} …) match the catalog's groups,
     * name by name. Groups the catalog does not carry yet are skipped one by one.
     */
    @Test
    @SuppressWarnings("unchecked")
    void walletCustomerSessionValuesMatchTheCatalog() throws IOException, ReflectiveOperationException {
        assumeTrue(contracts != null, "contracts/products not found; outside the monorepo");
        Map<String, Class<?>> groups = new LinkedHashMap<>();
        groups.put("WalletCustomerSessionRevokeReason", WalletValues.CustomerSessionRevokeReason.class);
        groups.put("WalletCustomerSessionDeliveryChannel", WalletValues.CustomerSessionDeliveryChannel.class);
        groups.put("WalletCustomerSessionOtpPurpose", WalletValues.CustomerSessionOtpPurpose.class);
        groups.put("WalletCustomerEnrollmentStatus", WalletValues.CustomerEnrollmentStatus.class);
        groups.put("WalletCustomerIdentityStatus", WalletValues.CustomerIdentityStatus.class);
        groups.put("WalletCustomerAttachStatus", WalletValues.CustomerAttachStatus.class);
        groups.put("WalletCustomerSessionErrorCode", WalletValues.CustomerSessionErrorCode.class);
        Map<String, Map<String, Object>> catalog = section("wallet", "groups");
        int compared = 0;
        for (Map.Entry<String, Class<?>> constants : groups.entrySet()) {
            Map<String, Object> group = catalog.get(constants.getKey());
            if (group == null) {
                continue;
            }
            Map<String, Object> values = (Map<String, Object>) group.get("values");
            for (Map.Entry<String, Object> value : values.entrySet()) {
                assertEquals(value.getValue(), constants.getValue().getField(value.getKey()).get(null),
                        "wallet " + constants.getKey() + "." + value.getKey());
            }
            compared++;
        }
        assumeTrue(compared > 0, "the catalog carries no wallet customer session groups yet");
    }

    @SuppressWarnings("unchecked")
    static void assertRoutes(String product, String groupName, Map<String, Route> table) throws IOException {
        Map<String, Object> group = section(product, "groups").get(groupName);
        assumeTrue(group != null, product + " has no " + groupName + " group");
        assertEquals("routes", group.get("kind"), groupName);
        Map<String, Map<String, Object>> catalog = (Map<String, Map<String, Object>>) group.get("values");
        assertEquals(List.copyOf(catalog.keySet()), List.copyOf(table.keySet()), groupName + " route names");
        for (Map.Entry<String, Map<String, Object>> row : catalog.entrySet()) {
            String label = groupName + "." + row.getKey();
            Map<String, Object> expected = row.getValue();
            Route route = table.get(row.getKey());
            assertEquals(expected.get("method"), route.method(), label + " method");
            assertEquals(expected.get("path"), route.path(), label + " path");
            Object key = expected.get("idempotencyKey");
            if (key instanceof String rule) {
                assertEquals(rule, route.keyRule().wire(), label + " idempotencyKey");
            } else {
                assertEquals(Boolean.TRUE.equals(key), route.idempotencyKey(), label + " idempotencyKey");
                // Node: idempotencyKey false + idempotencyKeyOptional true = the key is accepted, not required.
                assertEquals(Boolean.TRUE.equals(expected.get("idempotencyKeyOptional")),
                        route.keyRule() == Route.KeyRule.OPTIONAL, label + " idempotencyKeyOptional");
            }
            if (expected.containsKey("stepUp")) {
                assertEquals(expected.get("stepUp"), route.stepUp(), label + " stepUp");
            }
            assertEquals(Boolean.TRUE.equals(expected.get("free")), route.free(), label + " free");
            assertEquals(Boolean.TRUE.equals(expected.get("optionalBody")), route.optionalBody(),
                    label + " optionalBody");
            assertEquals(Boolean.TRUE.equals(expected.get("anyQuery")), route.anyQuery(), label + " anyQuery");
            assertEquals(Boolean.TRUE.equals(expected.get("screening")), route.screening(), label + " screening");
            assertEquals(Boolean.TRUE.equals(expected.get("binary")), route.binary(), label + " binary");
            assertEquals(list(expected, "required"), route.required(), label + " required");
            assertEquals(list(expected, "optional"), route.optional(), label + " optional");
            assertEquals(list(expected, "anyOf"), route.anyOf(), label + " anyOf");
            assertEquals(list(expected, "query"), route.query(), label + " query");
        }
    }

    @SuppressWarnings("unchecked")
    static List<String> list(Map<String, Object> row, String key) {
        Object value = row.get(key);
        return value == null ? List.of() : (List<String>) value;
    }
}
