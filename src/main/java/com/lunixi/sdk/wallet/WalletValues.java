package com.lunixi.sdk.wallet;

import java.util.List;
import java.util.regex.Pattern;

/** Wallet wire values ({@code /api/v1/wallet}). The same sets as the Node and PHP SDKs. */
public final class WalletValues {

    private WalletValues() {
    }

    /** {@code accountType} of an end user. */
    public static final class AccountType {
        public static final String PERSONAL = "PERSONAL";
        public static final String BUSINESS = "BUSINESS";
        public static final List<String> ALL = List.of(PERSONAL, BUSINESS);

        private AccountType() {
        }
    }

    /** {@code status} of an end user. */
    public static final class EndUserStatus {
        public static final String ACTIVE = "ACTIVE";
        public static final String FROZEN = "FROZEN";
        public static final String CLOSED = "CLOSED";
        public static final List<String> ALL = List.of(ACTIVE, FROZEN, CLOSED);

        private EndUserStatus() {
        }
    }

    /** {@code kycLevel} of an end user. */
    public static final class KycLevel {
        public static final String NONE = "NONE";
        public static final String LOW = "LOW";
        public static final String SUBSTANTIAL = "SUBSTANTIAL";
        public static final String HIGH = "HIGH";
        public static final List<String> ALL = List.of(NONE, LOW, SUBSTANTIAL, HIGH);

        private KycLevel() {
        }
    }

    /** {@code otpChannel} of a two-step money movement. */
    public static final class OtpChannel {
        public static final String EMAIL = "EMAIL";
        public static final String SMS = "SMS";
        public static final String PUSH = "PUSH";
        public static final List<String> ALL = List.of(EMAIL, SMS, PUSH);

        private OtpChannel() {
        }
    }

    /** {@code qrType}. Static codes carry no amount; dynamic ones require it. */
    public static final class QrType {
        public static final String P2P_STATIC = "P2P_STATIC";
        public static final String P2P_DYNAMIC = "P2P_DYNAMIC";
        public static final String MERCHANT_STATIC = "MERCHANT_STATIC";
        public static final String MERCHANT_DYNAMIC = "MERCHANT_DYNAMIC";
        public static final List<String> ALL = List.of(P2P_STATIC, P2P_DYNAMIC, MERCHANT_STATIC, MERCHANT_DYNAMIC);

        private QrType() {
        }
    }

    /** {@code format} of {@link WalletQr#image}. */
    public static final class QrImageFormat {
        public static final String SVG = "svg";
        public static final String PNG = "png";
        public static final List<String> ALL = List.of(SVG, PNG);

        private QrImageFormat() {
        }
    }

    /** {@code targetType} of a bulk payout item. */
    public static final class BulkTargetType {
        public static final String WALLET = "WALLET";
        public static final String IBAN = "IBAN";
        public static final List<String> ALL = List.of(WALLET, IBAN);

        private BulkTargetType() {
        }
    }

    /** {@code status} of a corporate account. */
    public static final class CorporateAccountStatus {
        public static final String ACTIVE = "ACTIVE";
        public static final String ARCHIVED = "ARCHIVED";
        public static final List<String> ALL = List.of(ACTIVE, ARCHIVED);

        private CorporateAccountStatus() {
        }
    }

    /** {@code reason} of a customer session revoke. */
    public static final class CustomerSessionRevokeReason {
        public static final String USER_DELETED = "USER_DELETED";
        public static final String WALLET_DETACHED = "WALLET_DETACHED";
        public static final String CREDENTIALS_CHANGED = "CREDENTIALS_CHANGED";
        public static final List<String> ALL = List.of(USER_DELETED, WALLET_DETACHED, CREDENTIALS_CHANGED);

        private CustomerSessionRevokeReason() {
        }
    }

    /** Where the session code was sent (information only; the merchant does not choose it). */
    public static final class CustomerSessionDeliveryChannel {
        public static final String EMAIL = "EMAIL";
        public static final String SMS = "SMS";
        public static final List<String> ALL = List.of(EMAIL, SMS);

        private CustomerSessionDeliveryChannel() {
        }
    }

    /** {@code MERCHANT_LOGIN} = first activation; {@code LOGIN} / {@code DEVICE_VERIFY} = an active customer signing in again. */
    public static final class CustomerSessionOtpPurpose {
        public static final String MERCHANT_LOGIN = "MERCHANT_LOGIN";
        public static final String LOGIN = "LOGIN";
        public static final String DEVICE_VERIFY = "DEVICE_VERIFY";
        public static final List<String> ALL = List.of(MERCHANT_LOGIN, LOGIN, DEVICE_VERIFY);

        private CustomerSessionOtpPurpose() {
        }
    }

    /** {@code enrollment.status} of a create-end-user answer that carried {@code customerContact}. */
    public static final class CustomerEnrollmentStatus {
        public static final String CREATED = "CREATED";
        public static final String ALREADY_ENROLLED = "ALREADY_ENROLLED";
        public static final String LINKED_EXISTING = "LINKED_EXISTING";
        public static final List<String> ALL = List.of(CREATED, ALREADY_ENROLLED, LINKED_EXISTING);

        private CustomerEnrollmentStatus() {
        }
    }

    /** Status of the customer's wallet identity. */
    public static final class CustomerIdentityStatus {
        public static final String PENDING_ACTIVATION = "PENDING_ACTIVATION";
        public static final String ACTIVE = "ACTIVE";
        public static final List<String> ALL = List.of(PENDING_ACTIVATION, ACTIVE);

        private CustomerIdentityStatus() {
        }
    }

    /** Whether the end user was attached to the wallet identity now or before. */
    public static final class CustomerAttachStatus {
        public static final String ATTACHED = "ATTACHED";
        public static final String ALREADY_ATTACHED = "ALREADY_ATTACHED";
        public static final List<String> ALL = List.of(ATTACHED, ALREADY_ATTACHED);

        private CustomerAttachStatus() {
        }
    }

    /**
     * Error codes of the customer session routes and of the portal calls made with its tokens: only the codes the
     * gateway really returns. A missing key permission is always 403 {@code auth.permission.forbidden} on these routes
     * (body {@code required}, {@code missing}), never {@code WALLET_INSUFFICIENT_SCOPE}. {@code AUTH_UPSTREAM_ERROR}
     * (502) is returned by the customer session routes only.
     */
    public static final class CustomerSessionErrorCode {
        public static final String PERMISSION_FORBIDDEN = "auth.permission.forbidden";
        public static final String RATE_LIMIT_EXCEEDED = "RATE_LIMIT_EXCEEDED";
        public static final String NOT_FOUND = "WALLET_NOT_FOUND";
        public static final String CONTACT_PINNED = "WALLET_CUSTOMER_CONTACT_PINNED";
        public static final String CONTACT_CONFLICT = "WALLET_CUSTOMER_CONTACT_CONFLICT";
        public static final String ENDUSER_ATTACH_MISMATCH = "WALLET_ENDUSER_ATTACH_MISMATCH";
        public static final String ATTACH_UNCONFIRMED = "WALLET_CUSTOMER_ATTACH_UNCONFIRMED";
        public static final String NOT_ENROLLED = "WALLET_CUSTOMER_NOT_ENROLLED";
        public static final String STATE_INVALID = "WALLET_STATE_INVALID";
        public static final String STORE_NAME_UNAVAILABLE = "WALLET_STORE_NAME_UNAVAILABLE";
        public static final String SESSION_NOT_ISSUED = "WALLET_CUSTOMER_SESSION_NOT_ISSUED";
        public static final String REVOKE_INCOMPLETE = "WALLET_CUSTOMER_REVOKE_INCOMPLETE";
        public static final String SESSION_BINDING_MISMATCH = "AUTH_SESSION_BINDING_MISMATCH";
        public static final String SESSION_BINDING_REQUIRED = "AUTH_SESSION_BINDING_REQUIRED";
        public static final String REFRESH_REUSED = "AUTH_REFRESH_REUSED";
        public static final String REFRESH_INVALID = "AUTH_REFRESH_INVALID";
        public static final String REFRESH_IN_PROGRESS = "AUTH_REFRESH_IN_PROGRESS";
        public static final String SESSION_EXPIRED = "AUTH_SESSION_EXPIRED";
        public static final String CUSTOMER_SESSION_INVALID = "AUTH_CUSTOMER_SESSION_INVALID";
        public static final String CUSTOMER_REAUTH_REQUIRED = "AUTH_CUSTOMER_REAUTH_REQUIRED";
        public static final String DEVICE_REVERIFY_REQUIRED = "AUTH_DEVICE_REVERIFY_REQUIRED";
        public static final String MERCHANT_SESSION_INPUT_INVALID = "AUTH_MERCHANT_SESSION_INPUT_INVALID";
        public static final String MERCHANT_SESSION_UNAVAILABLE = "AUTH_MERCHANT_SESSION_UNAVAILABLE";
        public static final String MERCHANT_SESSION_RATE_LIMITED = "AUTH_MERCHANT_SESSION_RATE_LIMITED";
        public static final String MERCHANT_SESSION_PASSWORD_NOT_EXPECTED = "AUTH_MERCHANT_SESSION_PASSWORD_NOT_EXPECTED";
        public static final String MERCHANT_REVOKE_REASON_INVALID = "AUTH_MERCHANT_REVOKE_REASON_INVALID";
        public static final String CUSTOMER_PHONE_INVALID = "AUTH_CUSTOMER_PHONE_INVALID";
        public static final String CUSTOMER_EMAIL_REQUIRED = "AUTH_CUSTOMER_EMAIL_REQUIRED";
        public static final String CUSTOMER_PASSWORD_REQUIRED = "AUTH_CUSTOMER_PASSWORD_REQUIRED";
        public static final String CUSTOMER_PASSWORD_EXPIRED = "AUTH_CUSTOMER_PASSWORD_EXPIRED";
        public static final String CUSTOMER_OTP_DESTINATION_NOT_VERIFIED = "AUTH_CUSTOMER_OTP_DESTINATION_NOT_VERIFIED";
        public static final String INVALID_CREDENTIALS = "AUTH_INVALID_CREDENTIALS";
        public static final String CREDENTIAL_BINDING_MISMATCH = "AUTH_CREDENTIAL_BINDING_MISMATCH";
        public static final String ACCOUNT_NOT_ACTIVE = "AUTH_ACCOUNT_NOT_ACTIVE";
        public static final String ACCOUNT_LOCKED = "AUTH_ACCOUNT_LOCKED";
        public static final String CONTACT_SYNC_PENDING = "AUTH_CONTACT_SYNC_PENDING";
        public static final String OTP_INVALID = "AUTH_OTP_INVALID";
        public static final String OTP_INVALID_INPUT = "AUTH_OTP_INVALID_INPUT";
        public static final String OTP_VERIFY_FAILED = "AUTH_OTP_VERIFY_FAILED";
        public static final String OTP_EXPIRED = "AUTH_OTP_EXPIRED";
        public static final String OTP_NOT_PENDING = "AUTH_OTP_NOT_PENDING";
        public static final String OTP_FRESH_START_REQUIRED = "AUTH_OTP_FRESH_START_REQUIRED";
        public static final String OTP_RESEND_THROTTLED = "AUTH_OTP_RESEND_THROTTLED";
        public static final String OTP_ACCOUNT_LOCKED = "AUTH_OTP_ACCOUNT_LOCKED";
        public static final String OTP_ACCOUNT_UNAVAILABLE = "AUTH_OTP_ACCOUNT_UNAVAILABLE";
        public static final String OTP_DEVICE_UNAVAILABLE = "AUTH_OTP_DEVICE_UNAVAILABLE";
        public static final String OTP_CHANNEL_UNAVAILABLE = "AUTH_OTP_CHANNEL_UNAVAILABLE";
        public static final String SERVICE_UNAVAILABLE = "AUTH_SERVICE_UNAVAILABLE";
        public static final String INTERNAL_ERROR = "AUTH_INTERNAL_ERROR";
        public static final String UPSTREAM_ERROR = "AUTH_UPSTREAM_ERROR";
        public static final String CONTACT_CHANGE_IN_PROGRESS = "AUTH_CONTACT_CHANGE_IN_PROGRESS";
        public static final String CUSTOMER_IDENTITY_NOT_FOUND = "AUTH_CUSTOMER_IDENTITY_NOT_FOUND";
        public static final String PHONE_VERIFICATION_BINDING_INVALID = "AUTH_CUSTOMER_PHONE_VERIFICATION_BINDING_INVALID";
        public static final String PHONE_VERIFICATION_REJECTED = "AUTH_CUSTOMER_PHONE_VERIFICATION_REJECTED";
        public static final String PHONE_VERIFICATION_UNAVAILABLE = "AUTH_CUSTOMER_PHONE_VERIFICATION_UNAVAILABLE";
        /** Every code above, in table order. */
        public static final List<String> ALL = List.of(
                PERMISSION_FORBIDDEN,
                RATE_LIMIT_EXCEEDED,
                NOT_FOUND,
                CONTACT_PINNED,
                CONTACT_CONFLICT,
                ENDUSER_ATTACH_MISMATCH,
                ATTACH_UNCONFIRMED,
                NOT_ENROLLED,
                STATE_INVALID,
                STORE_NAME_UNAVAILABLE,
                SESSION_NOT_ISSUED,
                REVOKE_INCOMPLETE,
                SESSION_BINDING_MISMATCH,
                SESSION_BINDING_REQUIRED,
                REFRESH_REUSED,
                REFRESH_INVALID,
                REFRESH_IN_PROGRESS,
                SESSION_EXPIRED,
                CUSTOMER_SESSION_INVALID,
                CUSTOMER_REAUTH_REQUIRED,
                DEVICE_REVERIFY_REQUIRED,
                MERCHANT_SESSION_INPUT_INVALID,
                MERCHANT_SESSION_UNAVAILABLE,
                MERCHANT_SESSION_RATE_LIMITED,
                MERCHANT_SESSION_PASSWORD_NOT_EXPECTED,
                MERCHANT_REVOKE_REASON_INVALID,
                CUSTOMER_PHONE_INVALID,
                CUSTOMER_EMAIL_REQUIRED,
                CUSTOMER_PASSWORD_REQUIRED,
                CUSTOMER_PASSWORD_EXPIRED,
                CUSTOMER_OTP_DESTINATION_NOT_VERIFIED,
                INVALID_CREDENTIALS,
                CREDENTIAL_BINDING_MISMATCH,
                ACCOUNT_NOT_ACTIVE,
                ACCOUNT_LOCKED,
                CONTACT_SYNC_PENDING,
                OTP_INVALID,
                OTP_INVALID_INPUT,
                OTP_VERIFY_FAILED,
                OTP_EXPIRED,
                OTP_NOT_PENDING,
                OTP_FRESH_START_REQUIRED,
                OTP_RESEND_THROTTLED,
                OTP_ACCOUNT_LOCKED,
                OTP_ACCOUNT_UNAVAILABLE,
                OTP_DEVICE_UNAVAILABLE,
                OTP_CHANNEL_UNAVAILABLE,
                SERVICE_UNAVAILABLE,
                INTERNAL_ERROR,
                UPSTREAM_ERROR,
                CONTACT_CHANGE_IN_PROGRESS,
                CUSTOMER_IDENTITY_NOT_FOUND,
                PHONE_VERIFICATION_BINDING_INVALID,
                PHONE_VERIFICATION_REJECTED,
                PHONE_VERIFICATION_UNAVAILABLE);

        private CustomerSessionErrorCode() {
        }
    }

    /**
     * {@code 422} password policy refusals of {@code complete} ({@code newPassword}). The code is not consumed: ask for
     * another password and complete again with the same code.
     */
    public static final List<String> CUSTOMER_PASSWORD_POLICY_CODES = List.of(
            "AUTH_CUSTOMER_PASSWORD_TOO_SHORT",
            "AUTH_CUSTOMER_PASSWORD_TOO_LONG",
            "AUTH_CUSTOMER_PASSWORD_SEQUENTIAL",
            "AUTH_CUSTOMER_PASSWORD_REPEATED",
            "AUTH_CUSTOMER_PASSWORD_DATE_PATTERN",
            "AUTH_CUSTOMER_PASSWORD_CONTAINS_PHONE",
            "AUTH_CUSTOMER_PASSWORD_TOO_COMMON",
            "AUTH_CUSTOMER_PASSWORD_INVALID",
            "AUTH_CUSTOMER_PASSWORD_REUSED");

    /** {@code customerContact} of {@code createEndUser}: the code address, pinned for good. */
    public static final List<String> CUSTOMER_CONTACT_FIELDS = List.of("email");
    /** The longest {@code customerContact.email}. */
    public static final int CUSTOMER_CONTACT_EMAIL_MAX = 160;

    /** Movements a fee can be defined for: {@code operationType} of {@code fees().quote} (15). Card spending
     * ({@code CARD_AUTH}) is charged on the authorisation. */
    public static final class FeeOperationType {
        public static final String W2W_TRANSFER = "W2W_TRANSFER";
        public static final String W2IBAN_WITHDRAW = "W2IBAN_WITHDRAW";
        public static final String WITHDRAW_BANK = "WITHDRAW_BANK";
        public static final String TOPUP_CARD = "TOPUP_CARD";
        public static final String TOPUP_AGENT = "TOPUP_AGENT";
        public static final String PAYMENT_BUY = "PAYMENT_BUY";
        public static final String BILL_PAY = "BILL_PAY";
        public static final String CASHOUT_ATM = "CASHOUT_ATM";
        public static final String CASHOUT_QR = "CASHOUT_QR";
        public static final String TOPUP_TRANSFER = "TOPUP_TRANSFER";
        public static final String BULK_PAYOUT_WALLET = "BULK_PAYOUT_WALLET";
        public static final String BULK_PAYOUT_IBAN = "BULK_PAYOUT_IBAN";
        public static final String CRYPTO_SWAP = "CRYPTO_SWAP";
        public static final String CRYPTO_TRANSFER = "CRYPTO_TRANSFER";
        public static final String CARD_AUTH = "CARD_AUTH";
        public static final List<String> ALL = List.of(
                W2W_TRANSFER, W2IBAN_WITHDRAW, WITHDRAW_BANK, TOPUP_CARD, TOPUP_AGENT, PAYMENT_BUY, BILL_PAY,
                CASHOUT_ATM, CASHOUT_QR, TOPUP_TRANSFER, BULK_PAYOUT_WALLET, BULK_PAYOUT_IBAN, CRYPTO_SWAP,
                CRYPTO_TRANSFER, CARD_AUTH);

        private FeeOperationType() {
        }
    }

    /** {@code operationType} of an operation. */
    public static final class OperationType {
        public static final String W2W_TRANSFER = "W2W_TRANSFER";
        public static final String W2IBAN_WITHDRAW = "W2IBAN_WITHDRAW";
        public static final String WITHDRAW_BANK = "WITHDRAW_BANK";
        public static final String TOPUP_CARD = "TOPUP_CARD";
        public static final String TOPUP_TRANSFER = "TOPUP_TRANSFER";
        public static final String TOPUP_AGENT = "TOPUP_AGENT";
        public static final String TOPUP_REFUND = "TOPUP_REFUND";
        public static final String PAYMENT_BUY = "PAYMENT_BUY";
        public static final String REFUND_CREDIT = "REFUND_CREDIT";
        public static final String CASHOUT_ATM = "CASHOUT_ATM";
        public static final String CASHOUT_QR = "CASHOUT_QR";
        public static final String BILL_PAY = "BILL_PAY";
        public static final String CRYPTO_SWAP = "CRYPTO_SWAP";
        public static final String CARD_AUTH = "CARD_AUTH";
        public static final String FEE_GOODWILL_CREDIT = "FEE_GOODWILL_CREDIT";
        public static final List<String> ALL = List.of(
                W2W_TRANSFER, W2IBAN_WITHDRAW, WITHDRAW_BANK, TOPUP_CARD, TOPUP_TRANSFER, TOPUP_AGENT, TOPUP_REFUND,
                PAYMENT_BUY, REFUND_CREDIT, CASHOUT_ATM, CASHOUT_QR, BILL_PAY, CRYPTO_SWAP, CARD_AUTH,
                FEE_GOODWILL_CREDIT);

        private OperationType() {
        }
    }

    /** {@code resultKind} of a fee quote and {@code feeResultKind} of an operation. */
    public static final class FeeResultKind {
        public static final String NO_TARIFF = "NO_TARIFF";
        public static final String TARIFF = "TARIFF";
        public static final String OWN_FEE = "OWN_FEE";
        public static final String DISCOUNT = "DISCOUNT";
        public static final String FREE = "FREE";
        public static final String ALLOWANCE = "ALLOWANCE";
        public static final List<String> ALL = List.of(NO_TARIFF, TARIFF, OWN_FEE, DISCOUNT, FREE, ALLOWANCE);

        private FeeResultKind() {
        }
    }

    /** {@code feeReason} the customer portal returns (no internal rule key). */
    public static final class FeeReason {
        public static final String NO_FEE = "NO_FEE";
        public static final String TARIFF = "TARIFF";
        public static final String OWN_FEE = "OWN_FEE";
        public static final String DISCOUNT = "DISCOUNT";
        public static final String FREE = "FREE";
        public static final String ALLOWANCE = "ALLOWANCE";
        public static final List<String> ALL = List.of(NO_FEE, TARIFF, OWN_FEE, DISCOUNT, FREE, ALLOWANCE);

        private FeeReason() {
        }
    }

    /** {@code rail} of a fee quote (IBAN transfer / bank withdrawal). */
    public static final class FeeRail {
        public static final String FAST = "FAST";
        public static final String EFT = "EFT";
        public static final String HAVALE = "HAVALE";
        public static final List<String> ALL = List.of(FAST, EFT, HAVALE);

        private FeeRail() {
        }
    }

    /** {@code recipientType} of a fee quote (wallet-to-wallet transfer). */
    public static final class FeeRecipientType {
        public static final String PERSONAL = "PERSONAL";
        public static final String BUSINESS = "BUSINESS";
        public static final List<String> ALL = List.of(PERSONAL, BUSINESS);

        private FeeRecipientType() {
        }
    }

    /** {@code spendRegion} of a card spending ({@code CARD_AUTH}) fee quote. */
    public static final class FeeSpendRegion {
        public static final String DOMESTIC = "DOMESTIC";
        public static final String INTERNATIONAL = "INTERNATIONAL";
        public static final List<String> ALL = List.of(DOMESTIC, INTERNATIONAL);

        private FeeSpendRegion() {
        }
    }

    /** {@code cardEntryMode} of a card spending ({@code CARD_AUTH}) fee quote: how the card was used. */
    public static final class FeeCardEntryMode {
        public static final String CONTACTLESS = "CONTACTLESS";
        public static final String CHIP = "CHIP";
        public static final String ECOMMERCE = "ECOMMERCE";
        public static final String OTHER = "OTHER";
        public static final List<String> ALL = List.of(CONTACTLESS, CHIP, ECOMMERCE, OTHER);

        private FeeCardEntryMode() {
        }
    }

    /** {@code clamp} of a fee quote: raised to the minimum or cut to the maximum. */
    public static final class FeeClamp {
        public static final String MIN = "MIN";
        public static final String MAX = "MAX";
        public static final List<String> ALL = List.of(MIN, MAX);

        private FeeClamp() {
        }
    }

    /** Unit of a free allowance: movements or a minor-unit amount. */
    public static final class FeeAllowanceUnit {
        public static final String COUNT = "COUNT";
        public static final String AMOUNT = "AMOUNT";
        public static final List<String> ALL = List.of(COUNT, AMOUNT);

        private FeeAllowanceUnit() {
        }
    }

    /** Period of a free allowance. */
    public static final class FeeAllowancePeriod {
        public static final String DAY = "DAY";
        public static final String WEEK = "WEEK";
        public static final String MONTH = "MONTH";
        public static final String YEAR = "YEAR";
        public static final String LIFETIME = "LIFETIME";
        public static final List<String> ALL = List.of(DAY, WEEK, MONTH, YEAR, LIFETIME);

        private FeeAllowancePeriod() {
        }
    }

    /** {@code initiationChannel} of an operation: where it was started (set by the gateway). */
    public static final class InitiationChannel {
        public static final String APP = "APP";
        public static final String API = "API";
        public static final String PANEL = "PANEL";
        public static final String QR_MERCHANT = "QR_MERCHANT";
        public static final String QR_P2P = "QR_P2P";
        public static final String TERMINAL = "TERMINAL";
        public static final String CPM = "CPM";
        public static final String INVOICE = "INVOICE";
        public static final String AGENT = "AGENT";
        public static final String ATM = "ATM";
        public static final String CARD_NETWORK = "CARD_NETWORK";
        public static final String BANK_INBOUND = "BANK_INBOUND";
        public static final String BULK = "BULK";
        public static final String SYSTEM = "SYSTEM";
        public static final List<String> ALL = List.of(
                APP, API, PANEL, QR_MERCHANT, QR_P2P, TERMINAL, CPM, INVOICE, AGENT, ATM, CARD_NETWORK, BANK_INBOUND,
                BULK, SYSTEM);

        private InitiationChannel() {
        }
    }

    /**
     * {@code feeStatus} of a card spend (portal card movements): {@code NONE} no fee; {@code RESERVED} the
     * authorisation is open, the reserved fee is shown; {@code CHARGED} the spend cleared, the fee taken is shown;
     * {@code RETURNED} declined, reversed or expired: the reserved fee is shown and {@code totalCharge} is "0".
     */
    public static final class CardFeeStatus {
        public static final String NONE = "NONE";
        public static final String RESERVED = "RESERVED";
        public static final String CHARGED = "CHARGED";
        public static final String RETURNED = "RETURNED";
        public static final List<String> ALL = List.of(NONE, RESERVED, CHARGED, RETURNED);

        private CardFeeStatus() {
        }
    }

    /** {@code unit} of a basket item (how {@code quantity} is counted); the gateway default is {@code PIECE}. */
    public static final class BasketUnit {
        public static final String PIECE = "PIECE";
        public static final String KG = "KG";
        public static final String G = "G";
        public static final String L = "L";
        public static final String ML = "ML";
        public static final String M = "M";
        public static final String HOUR = "HOUR";
        public static final String DAY = "DAY";
        public static final String MONTH = "MONTH";
        public static final String SERVICE = "SERVICE";
        public static final List<String> ALL = List.of(PIECE, KG, G, L, ML, M, HOUR, DAY, MONTH, SERVICE);

        private BasketUnit() {
        }
    }

    /** 400 basket errors of the wallet payment, collect and QR routes; nothing is booked. */
    public static final class BasketErrorCode {
        /** {@code basketItems} is missing (payment request, collect, merchant dynamic QR). */
        public static final String REQUIRED = "WALLET_BASKET_REQUIRED";
        /** An item or {@code orderDescription} is not valid, or a basket was sent where none is taken. */
        public static final String INVALID = "WALLET_BASKET_INVALID";
        /** The item prices do not add up to {@code amount}. */
        public static final String TOTAL_MISMATCH = "WALLET_BASKET_TOTAL_MISMATCH";
        /** More than 200 items, or a basket larger than 128 KB. */
        public static final String TOO_LARGE = "WALLET_BASKET_TOO_LARGE";

        private BasketErrorCode() {
        }
    }

    /**
     * A basket item: the card basket item fields plus the optional wallet fields. {@code price} is the line total in
     * minor units and the prices add up to {@code amount}; with {@code unitPrice}, {@code price} =
     * {@code unitPrice} x {@code quantity} - {@code discountAmount}.
     */
    public static final class BasketItemFields {
        public static final List<String> REQUIRED = List.of("id", "name", "price", "category1", "itemType");
        public static final List<String> OPTIONAL = List.of("category2", "productCategory", "quantity", "unit",
                "unitPrice", "discountAmount", "vatRate", "vatAmount", "sku", "barcode", "description", "imageUrl",
                "productUrl");
        /** Item fields that carry a minor-unit amount string ({@code "0"} allowed). */
        public static final List<String> AMOUNT_FIELDS = List.of("price", "unitPrice", "discountAmount",
                "vatAmount");
        /** Basket fields of a payment / operation detail ({@code operation}); all null without a basket. */
        public static final List<String> DETAIL_FIELDS = List.of("basketItems", "orderDescription",
                "basketItemCount", "basketDigest");
        public static final int MAX_ITEMS = 200;
        public static final int ORDER_DESCRIPTION_MAX = 140;
        /** {@code quantity}: a decimal string with at most 3 fraction digits, greater than 0. */
        public static final String QUANTITY_PATTERN = "^(0|[1-9][0-9]{0,6})(\\.[0-9]{1,3})?$";
        /** {@code vatRate}: a percentage string between 0 and 100, at most 2 fraction digits. */
        public static final String VAT_RATE_PATTERN = "^(0|[1-9][0-9]?|100)(\\.[0-9]{1,2})?$";

        private BasketItemFields() {
        }
    }

    /**
     * {@code details} of 422 {@code WALLET_BULK_INSUFFICIENT_FUNDS} ({@code LunixiApiException#response()}):
     * minor-unit amounts in the batch currency; {@code requiredMinor} = amounts + fees + taxes,
     * {@code shortfallMinor} = what is missing.
     */
    public static final List<String> BULK_INSUFFICIENT_FUNDS_DETAIL_FIELDS = List.of("requiredMinor",
            "availableMinor", "shortfallMinor", "amountMinor", "feeTotalMinor", "taxTotalMinor", "currency");

    /**
     * A fee refund credit ({@code operationType} {@code FEE_GOODWILL_CREDIT}) carries {@code paymentPurpose}
     * {@code FEE_REFUND:<movement>} and {@code destinationRef} = the record the fee was taken on.
     */
    public static final class FeeRefund {
        public static final String PURPOSE_PREFIX = "FEE_REFUND:";
        private static final Pattern MOVEMENT = Pattern.compile("^[A-Z0-9_]{1,48}$");

        private FeeRefund() {
        }

        /**
         * The movement whose fee was refunded.
         *
         * @param paymentPurpose the operation's {@code paymentPurpose}
         * @return the movement ({@code FEE_REFUND:CASHOUT_ATM} gives {@code CASHOUT_ATM}), empty for any other
         *     purpose
         */
        public static java.util.Optional<String> movementOf(String paymentPurpose) {
            String value = paymentPurpose == null ? "" : paymentPurpose.trim();
            if (!value.startsWith(PURPOSE_PREFIX)) {
                return java.util.Optional.empty();
            }
            String movement = value.substring(PURPOSE_PREFIX.length());
            return MOVEMENT.matcher(movement).matches() ? java.util.Optional.of(movement)
                    : java.util.Optional.empty();
        }
    }

    /** Fee related error codes of the wallet routes. */
    public static final class FeeErrorCode {
        /** 400; with a {@code quote expired: … re-quote required} message the fee changed since the quote. */
        public static final String VALIDATION = "WALLET_VALIDATION";
        /** 400: the {@code feeQuoteToken} sent back was altered or is not readable. Quote again. */
        public static final String QUOTE_INVALID = "WALLET_INTEGRITY_INVALID";
        /** 422: a bulk payout with fees whose balance does not cover amounts + fees + taxes. */
        public static final String BULK_INSUFFICIENT_FUNDS = "WALLET_BULK_INSUFFICIENT_FUNDS";
        /**
         * 422: a card top-up whose fee + tax is not less than the amount, so nothing would reach the wallet. The
         * card is not charged; ask for a higher amount (the fee quote flags it with {@code amountTooLow}).
         */
        public static final String TOPUP_AMOUNT_TOO_LOW = "WALLET_TOPUP_AMOUNT_TOO_LOW";
        /** The customer's free allowance was used up by another operation. */
        public static final String ALLOWANCE_EXHAUSTED = "WALLET_FEE_ALLOWANCE_EXHAUSTED";

        private static final Pattern REQUOTE_MESSAGE =
                Pattern.compile("quote expired:.*re-quote required", Pattern.CASE_INSENSITIVE);

        private FeeErrorCode() {
        }

        /**
         * True when an {@code initiate…} call was refused because the fee shown to the customer is no longer the
         * fee that would be charged (the fee changed, the {@code feeQuoteToken} expired after 10 minutes, or it
         * belongs to another request). Quote again, show the new fee and ask the customer to confirm again; do not
         * retry silently.
         *
         * @param code    the error code ({@code LunixiApiException#getCode()})
         * @param message the error message ({@code LunixiApiException#getMessage()})
         * @return whether a new quote is needed
         */
        public static boolean isRequoteRequired(String code, String message) {
            if (QUOTE_INVALID.equals(code)) {
                return true;
            }
            return VALIDATION.equals(code) && message != null && REQUOTE_MESSAGE.matcher(message).find();
        }
    }

    /**
     * {@code calculatorType} of a campaign. {@code nth_item_discount} {@code {nth 2..100, bps 1..10000, repeat?, pick?
     * CHEAPEST|MOST_EXPENSIVE, capMinor?}}, {@code fixed_price} {@code {priceMinor, quantity 1..100, repeat?,
     * capMinor?}}, {@code bundle} {@code {trigger, reward, rewardPriceMinor, maxPerBasket 1..100, capMinor?}} (the
     * basket calculators; bundle with CASHBACK only).
     */
    public static final class CampaignCalculatorType {
        public static final String FIXED_AMOUNT = "fixed_amount";
        public static final String PERCENTAGE = "percentage";
        public static final String TIERED = "tiered";
        public static final String MULTIPLIER = "multiplier";
        public static final String FEE_BASED = "fee_based";
        public static final String PROGRESSIVE = "progressive";
        public static final String NTH_ITEM_DISCOUNT = "nth_item_discount";
        public static final String FIXED_PRICE = "fixed_price";
        public static final String BUNDLE = "bundle";
        public static final List<String> ALL = List.of(FIXED_AMOUNT, PERCENTAGE, TIERED, MULTIPLIER, FEE_BASED,
                PROGRESSIVE, NTH_ITEM_DISCOUNT, FIXED_PRICE, BUNDLE);

        private CampaignCalculatorType() {
        }
    }

    /**
     * {@code applyMode} of a campaign: {@code CASHBACK} (default, after the payment) or {@code INSTANT} (at the till
     * before the payment: {@code payments().priceBasket} gives the {@code priceQuoteId}; cash CASHBACK campaigns with
     * an amount / basket calculator and wallet payments only).
     */
    public static final class CampaignApplyMode {
        public static final String CASHBACK = "CASHBACK";
        public static final String INSTANT = "INSTANT";
        public static final List<String> ALL = List.of(CASHBACK, INSTANT);

        private CampaignApplyMode() {
        }
    }

    /**
     * {@code redemptionChannel} of a COUPON campaign, fixed at creation: {@code WALLET} (default) or {@code PARTNER}
     * ({@code partnerName}, at most 80, required; the partner redeems with its own key).
     */
    public static final class CouponRedemptionChannel {
        public static final String WALLET = "WALLET";
        public static final String PARTNER = "PARTNER";
        public static final List<String> ALL = List.of(WALLET, PARTNER);

        private CouponRedemptionChannel() {
        }
    }

    /** {@code coupon.status} of the partner coupon verify / redeem answers. */
    public static final class PartnerCouponStatus {
        public static final String VALID = "VALID";
        public static final String REDEEMED = "REDEEMED";
        public static final String EXPIRED = "EXPIRED";
        public static final String INACTIVE = "INACTIVE";
        public static final String NOT_CLAIMED = "NOT_CLAIMED";
        public static final List<String> ALL = List.of(VALID, REDEEMED, EXPIRED, INACTIVE, NOT_CLAIMED);

        private PartnerCouponStatus() {
        }
    }

    /** {@code status} of a funding card setup. */
    public static final class FundingCardSetupStatus {
        public static final String PENDING = "PENDING";
        public static final String COMPLETED = "COMPLETED";
        public static final String FAILED = "FAILED";
        public static final List<String> ALL = List.of(PENDING, COMPLETED, FAILED);

        private FundingCardSetupStatus() {
        }
    }

    /** {@code failureReason} of a FAILED funding card setup ({@code reason} of {@code wallet.funding_card.failed}). */
    public static final class FundingCardFailureReason {
        public static final String CARD_VERIFICATION_FAILED = "CARD_VERIFICATION_FAILED";
        public static final String EXPIRED = "EXPIRED";
        public static final String CARD_NOT_SAVED = "CARD_NOT_SAVED";
        public static final String CARD_STORAGE_DISABLED = "CARD_STORAGE_DISABLED";
        public static final List<String> ALL = List.of(CARD_VERIFICATION_FAILED, EXPIRED, CARD_NOT_SAVED,
                CARD_STORAGE_DISABLED);

        private FundingCardFailureReason() {
        }
    }

    /**
     * {@code paymentMethods} of a card top-up (at most 16): narrows the program's top-up form setting only; a method
     * the program does not offer is a 400.
     */
    public static final class TopupFormMethod {
        public static final String CARD = "CARD";
        public static final String BANK_TRANSFER = "BANK_TRANSFER";
        public static final String OPEN_BANKING = "OPEN_BANKING";
        public static final String SHOPPING_LOAN = "SHOPPING_LOAN";
        public static final List<String> ALL = List.of(CARD, BANK_TRANSFER, OPEN_BANKING, SHOPPING_LOAN);

        private TopupFormMethod() {
        }
    }

    /**
     * Errors of a payment sent with {@code priceQuoteId}: the quote must be paid by the same customer, terminal, basket
     * and amount, within 2 minutes, once. Price the basket again on any of them.
     */
    public static final class PriceQuoteErrorCode {
        /** 422: the quote is not readable or not for this payment. */
        public static final String INVALID = "WALLET_PRICE_QUOTE_INVALID";
        /** 410: the quote is older than 2 minutes. */
        public static final String EXPIRED = "WALLET_PRICE_QUOTE_EXPIRED";
        /** 409: the quote was already used by another payment. */
        public static final String USED = "WALLET_PRICE_QUOTE_USED";
        /** 409: the customer, terminal, basket or amount differs from the priced one. */
        public static final String MISMATCH = "WALLET_PRICE_QUOTE_MISMATCH";
        /** 404: no such quote. */
        public static final String NOT_FOUND = "WALLET_PRICE_QUOTE_NOT_FOUND";

        private PriceQuoteErrorCode() {
        }
    }

    /**
     * Error codes of the shopping-loan top-up steps ({@code loan/verification}, {@code loan/verification/resend},
     * {@code loan/offers}, {@code loan/start}).
     */
    public static final class LoanTopupErrorCode {
        /** 422: wrong one-time code; {@code details.attemptsRemaining}. */
        public static final String CODE_INVALID = "WALLET_LOAN_CODE_INVALID";
        /** 429: too many wrong codes; start a new verification. */
        public static final String OTP_MAX_ATTEMPTS = "WALLET_OTP_MAX_ATTEMPTS";
        /** 410: the code expired. */
        public static final String OTP_EXPIRED = "WALLET_OTP_EXPIRED";
        /** 404: no verification for this top-up. */
        public static final String OTP_NOT_FOUND = "WALLET_OTP_NOT_FOUND";
        /** 429: a new code is not available yet; {@code details.retryAfterSeconds}. */
        public static final String OTP_COOLDOWN = "WALLET_OTP_COOLDOWN";
        /** 429: the most codes for this top-up were sent. */
        public static final String OTP_RESEND_LIMIT = "WALLET_OTP_RESEND_LIMIT";
        /** 422: the applicant's details were refused; {@code details.field}. */
        public static final String APPLICANT_INVALID = "WALLET_LOAN_APPLICANT_INVALID";
        /** 422: no loan offer for this customer. */
        public static final String NOT_ELIGIBLE = "WALLET_LOAN_NOT_ELIGIBLE";
        /** 409: the top-up is not at this step. */
        public static final String OPERATION_STATE_INVALID = "WALLET_OPERATION_STATE_INVALID";
        /** 503: the payment side is unavailable; retry later. */
        public static final String PAYMENT_UNAVAILABLE = "WALLET_PAYMENT_UNAVAILABLE";
        public static final List<String> ALL = List.of(CODE_INVALID, OTP_MAX_ATTEMPTS, OTP_EXPIRED, OTP_NOT_FOUND,
                OTP_COOLDOWN, OTP_RESEND_LIMIT, APPLICANT_INVALID, NOT_ELIGIBLE, OPERATION_STATE_INVALID,
                PAYMENT_UNAVAILABLE);

        private LoanTopupErrorCode() {
        }
    }
}
