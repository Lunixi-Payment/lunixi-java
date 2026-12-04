package com.lunixi.sdk.bankconnect;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Bank account wire values and query filters ({@code /api/v1/bank-connect}, product {@code BANK_CONNECT}). The same
 * sets as the Node SDK's {@code bank-connect-values.js} and the PHP SDK's {@code BankConnect\*} constants.
 */
public final class BankConnectValues {

    /** Query filters each read accepts (the gateway rejects any other with 400). */
    public static final Map<String, List<String>> FILTERS = Map.of(
            "listBanks", List.of("limit", "cursor"),
            "listConnections", List.of("limit", "cursor", "status", "bankId"),
            "listAccounts", List.of("limit", "cursor", "connectionId", "bankId", "currency", "status"),
            "listBalances", List.of("limit", "cursor", "accountId", "currency"),
            "listTransactions", List.of("limit", "cursor", "accountId", "bookedFrom", "bookedTo", "direction",
                    "minAmountMinor", "maxAmountMinor", "canonicalType"));
    /** Largest page ({@code limit} 1–100; the gateway's default is 25). */
    public static final int MAX_LIMIT = 100;
    /** Most account ids one {@code accountId} filter may carry. */
    public static final int MAX_ACCOUNT_FILTER = 100;
    /** Widest {@code bookedFrom} … {@code bookedTo} window of one transaction request, in days. */
    public static final int BOOKED_RANGE_MAX_DAYS = 92;
    /** Longest opaque cursor. */
    public static final int CURSOR_MAX_LENGTH = 2048;
    /** Query filters each POS account read accepts ({@link BankPosClient}; the gateway rejects any other with 400). */
    public static final Map<String, List<String>> POS_FILTERS = Map.of(
            "listPosAccounts", List.of("limit", "cursor", "connectionId"),
            "listPosTerminals", List.of("limit", "cursor"),
            "listPosTransactions", List.of("limit", "cursor", "terminalId", "from", "to", "type", "cardBrand",
                    "minAmountMinor", "maxAmountMinor", "provisional"),
            "listPosStatement", List.of("limit", "cursor", "terminalId", "from", "to"));
    /** Widest {@code from} … {@code to} window of one POS transaction request, in days. */
    public static final int POS_TRANSACTION_RANGE_MAX_DAYS = 92;
    /** {@code cardBrand} of the POS transaction filter: 1–16 letters (VISA, MASTERCARD, TROY, AMEX). */
    public static final Pattern POS_CARD_BRAND_PATTERN = Pattern.compile("^[A-Za-z]{1,16}$");

    private BankConnectValues() {
    }

    /**
     * Status of a bank connection. Data is read only while a connection is {@code ACTIVE} or {@code DEGRADED}
     * ({@code DEGRADED}: the last reads from the bank failed, so the data may be older; see the account's
     * {@code freshness}). {@code requestSync} on any other status is 409 {@code bank_connect.connection.not_active}.
     */
    public static final class ConnectionStatus {
        public static final String PENDING_DOCUMENTS = "PENDING_DOCUMENTS";
        public static final String UNDER_REVIEW = "UNDER_REVIEW";
        public static final String PENDING_SETUP = "PENDING_SETUP";
        public static final String ACTIVE = "ACTIVE";
        public static final String DEGRADED = "DEGRADED";
        public static final String SUSPENDED = "SUSPENDED";
        public static final String DISCONNECTED = "DISCONNECTED";
        public static final List<String> ALL = List.of(PENDING_DOCUMENTS, UNDER_REVIEW, PENDING_SETUP, ACTIVE,
                DEGRADED, SUSPENDED, DISCONNECTED);

        private ConnectionStatus() {
        }
    }

    /** Status of a connected account. */
    public static final class AccountStatus {
        public static final String ACTIVE = "ACTIVE";
        public static final String INACTIVE = "INACTIVE";
        public static final List<String> ALL = List.of(ACTIVE, INACTIVE);

        private AccountStatus() {
        }
    }

    /** Money in ({@code CREDIT}) or out ({@code DEBIT}). {@code amountMinor} is always positive. */
    public static final class TransactionDirection {
        public static final String CREDIT = "CREDIT";
        public static final String DEBIT = "DEBIT";
        public static final List<String> ALL = List.of(CREDIT, DEBIT);

        private TransactionDirection() {
        }
    }

    /** Lunixi's bank-independent transaction type ({@code canonicalType}). */
    public static final class TransactionType {
        public static final String TRANSFER_IN = "TRANSFER_IN";
        public static final String TRANSFER_OUT = "TRANSFER_OUT";
        public static final String INTERNAL_IN = "INTERNAL_IN";
        public static final String INTERNAL_OUT = "INTERNAL_OUT";
        public static final String POS_SETTLEMENT = "POS_SETTLEMENT";
        public static final String POS_SETTLEMENT_REFUND = "POS_SETTLEMENT_REFUND";
        public static final String FEE = "FEE";
        public static final String TAX = "TAX";
        public static final String CASH_IN = "CASH_IN";
        public static final String CASH_OUT = "CASH_OUT";
        public static final String CARD = "CARD";
        public static final String LOAN = "LOAN";
        public static final String FX = "FX";
        public static final String INTEREST = "INTEREST";
        public static final String OTHER = "OTHER";
        public static final List<String> ALL = List.of(TRANSFER_IN, TRANSFER_OUT, INTERNAL_IN, INTERNAL_OUT,
                POS_SETTLEMENT, POS_SETTLEMENT_REFUND, FEE, TAX, CASH_IN, CASH_OUT, CARD, LOAN, FX, INTEREST, OTHER);

        private TransactionType() {
        }
    }

    /** {@code AVAILABLE}: the bank can be connected (connections are started in the Lunixi dashboard). */
    public static final class Availability {
        public static final String AVAILABLE = "AVAILABLE";
        public static final String COMING_SOON = "COMING_SOON";
        public static final List<String> ALL = List.of(AVAILABLE, COMING_SOON);

        private Availability() {
        }
    }

    /**
     * What a bank, a bank's provider or a connection offers ({@code capabilities}). {@code OUTGOING_TRANSFER} and
     * {@code FX_EXCHANGE}: the connection can send transfers ({@link BankConnectClient#transfers()}) and exchange
     * currency ({@link BankConnectClient#fx()}). {@code POS_ACQUIRING}: the bank's merchant (POS) records are read
     * ({@link BankConnectClient#posAccounts()}); it can be turned off like the other features. A connection's
     * {@code capabilities} lists only the features that are on ({@link CapabilityStatus#ENABLED}); its
     * {@code capabilityStatus} says why the others are not. Features are turned on and off in the Lunixi dashboard.
     */
    public static final class Capability {
        public static final String ACCOUNT_LIST = "ACCOUNT_LIST";
        public static final String BALANCE = "BALANCE";
        public static final String TRANSACTIONS = "TRANSACTIONS";
        public static final String OUTGOING_TRANSFER = "OUTGOING_TRANSFER";
        public static final String FX_EXCHANGE = "FX_EXCHANGE";
        public static final String POS_ACQUIRING = "POS_ACQUIRING";
        public static final List<String> ALL = List.of(ACCOUNT_LIST, BALANCE, TRANSACTIONS, OUTGOING_TRANSFER,
                FX_EXCHANGE, POS_ACQUIRING);

        private Capability() {
        }
    }

    /**
     * What kind of provider connects a bank ({@code kind} of a bank's {@code providers[]}): the bank's own channel
     * ({@code BANK_DIRECT}), an aggregator ({@code AGGREGATOR}) or the test bank ({@code SIMULATOR}). A later release
     * may add kinds; keep an unknown one.
     */
    public static final class ProviderKind {
        public static final String BANK_DIRECT = "BANK_DIRECT";
        public static final String AGGREGATOR = "AGGREGATOR";
        public static final String SIMULATOR = "SIMULATOR";
        public static final List<String> ALL = List.of(BANK_DIRECT, AGGREGATOR, SIMULATOR);

        private ProviderKind() {
        }
    }

    /**
     * How a connection through a provider is set up ({@code onboardingMode} of a bank's {@code providers[]}):
     * {@code MANUAL} (set up through the bank or a branch) or {@code API} (you enter the provider's credentials in the
     * dashboard).
     */
    public static final class OnboardingMode {
        public static final String MANUAL = "MANUAL";
        public static final String API = "API";
        public static final List<String> ALL = List.of(MANUAL, API);

        private OnboardingMode() {
        }
    }

    /**
     * State of one feature of a connection ({@code status} of a connection's {@code capabilityStatus[]}, one row per
     * feature: {@code capability}, {@code status}, optional {@code reason} and {@code since}). {@code DISABLED}: you
     * turned it off. {@code SETUP_REQUIRED}: the credentials or the signing certificate do not cover it yet.
     * {@code BANK_DENIED}: the bank refused access to it; the other features keep working. {@code UNAVAILABLE}: the
     * connection's provider does not offer it. A later release may add states; treat an unknown one as not enabled.
     */
    public static final class CapabilityStatus {
        public static final String ENABLED = "ENABLED";
        public static final String DISABLED = "DISABLED";
        public static final String SETUP_REQUIRED = "SETUP_REQUIRED";
        public static final String BANK_DENIED = "BANK_DENIED";
        public static final String UNAVAILABLE = "UNAVAILABLE";
        public static final List<String> ALL = List.of(ENABLED, DISABLED, SETUP_REQUIRED, BANK_DENIED, UNAVAILABLE);

        private CapabilityStatus() {
        }
    }

    /**
     * Why a feature of a connection is not enabled ({@code reason} of {@code capabilityStatus[]}):
     * {@code merchant_disabled} ({@code DISABLED}), {@code credential_fields} and {@code signing_certificate}
     * ({@code SETUP_REQUIRED}), {@code provider_denied} ({@code BANK_DENIED}), {@code not_supported_by_provider}
     * ({@code UNAVAILABLE}). A later release may add codes; keep an unknown one.
     */
    public static final class CapabilityStatusReason {
        public static final String MERCHANT_DISABLED = "merchant_disabled";
        public static final String CREDENTIAL_FIELDS = "credential_fields";
        public static final String SIGNING_CERTIFICATE = "signing_certificate";
        public static final String PROVIDER_DENIED = "provider_denied";
        public static final String NOT_SUPPORTED_BY_PROVIDER = "not_supported_by_provider";
        public static final List<String> ALL = List.of(MERCHANT_DISABLED, CREDENTIAL_FIELDS, SIGNING_CERTIFICATE,
                PROVIDER_DENIED, NOT_SUPPORTED_BY_PROVIDER);

        private CapabilityStatusReason() {
        }
    }

    /**
     * Codes of a connection's {@code statusReasonCode} that the SDK names; the field carries other short codes too, keep
     * an unknown one. {@code provider_migrated}: the connection was moved to another provider and is
     * {@code DISCONNECTED}; the new connection is announced by {@link BankConnectionEvents#PROVIDER_CHANGED}.
     */
    public static final class ConnectionStatusReason {
        public static final String PROVIDER_MIGRATED = "provider_migrated";
        public static final List<String> ALL = List.of(PROVIDER_MIGRATED);

        private ConnectionStatusReason() {
        }
    }

    /** How an account of the previous connection was matched to the new one ({@code matchedBy} of an account link). */
    public static final class AccountLinkMatchedBy {
        public static final String IBAN = "IBAN";
        public static final String ACCOUNT_NUMBER = "ACCOUNT_NUMBER";
        public static final List<String> ALL = List.of(IBAN, ACCOUNT_NUMBER);

        private AccountLinkMatchedBy() {
        }
    }

    /** {@code QUEUED}: the read starts now or is already waiting. {@code SCHEDULED}: it runs at {@code scheduledAt}. */
    public static final class SyncStatus {
        public static final String QUEUED = "QUEUED";
        public static final String SCHEDULED = "SCHEDULED";
        public static final List<String> ALL = List.of(QUEUED, SCHEDULED);

        private SyncStatus() {
        }
    }

    /**
     * Status of an outgoing transfer. {@code PENDING_OTP}: started in the dashboard, waiting for the user's e-mail
     * code (an API-key transfer never has it). {@code SUBMITTED}: approved and queued or sent to the bank.
     * {@code PROCESSING}: the bank is processing it. {@code COMPLETED}: the bank completed it; it can still become
     * {@code RETURNED}. {@code FAILED}, {@code RETURNED}, {@code CANCELED} are final.
     */
    public static final class TransferStatus {
        public static final String PENDING_OTP = "PENDING_OTP";
        public static final String SUBMITTED = "SUBMITTED";
        public static final String PROCESSING = "PROCESSING";
        public static final String COMPLETED = "COMPLETED";
        public static final String FAILED = "FAILED";
        public static final String RETURNED = "RETURNED";
        public static final String CANCELED = "CANCELED";
        public static final List<String> ALL = List.of(PENDING_OTP, SUBMITTED, PROCESSING, COMPLETED, FAILED,
                RETURNED, CANCELED);

        private TransferStatus() {
        }
    }

    /** The rail the bank chose: own accounts, same bank, FAST, EFT; {@code UNKNOWN} until it says. */
    public static final class TransferRail {
        public static final String INTERNAL = "INTERNAL";
        public static final String INTRABANK = "INTRABANK";
        public static final String FAST = "FAST";
        public static final String EFT = "EFT";
        public static final String UNKNOWN = "UNKNOWN";
        public static final List<String> ALL = List.of(INTERNAL, INTRABANK, FAST, EFT, UNKNOWN);

        private TransferRail() {
        }
    }

    /** When a previewed transfer arrives: {@code INSTANT} (internal, same bank, FAST) or {@code BANK_HOURS} (EFT). */
    public static final class TransferArrival {
        public static final String INSTANT = "INSTANT";
        public static final String BANK_HOURS = "BANK_HOURS";
        public static final String UNKNOWN = "UNKNOWN";
        public static final List<String> ALL = List.of(INSTANT, BANK_HOURS, UNKNOWN);

        private TransferArrival() {
        }
    }

    /** The receiving bank's FAST status in a route preview; {@code UNKNOWN} means EFT is used (safe default). */
    public static final class FastStatus {
        public static final String ACTIVE = "ACTIVE";
        public static final String NOT_PARTICIPANT = "NOT_PARTICIPANT";
        public static final String OUT_OF_SERVICE = "OUT_OF_SERVICE";
        public static final String UNKNOWN = "UNKNOWN";
        public static final List<String> ALL = List.of(ACTIVE, NOT_PARTICIPANT, OUT_OF_SERVICE, UNKNOWN);

        private FastStatus() {
        }
    }

    /**
     * Machine codes in the {@code notes} of {@link BankTransferClient#preview}: why a route was chosen. A later
     * release may add codes; keep an unknown one.
     */
    public static final class TransferPreviewNote {
        public static final String OWN_ACCOUNT_INTERNAL = "own_account_internal";
        public static final String OWN_ACCOUNT_OTHER_CONNECTION = "own_account_other_connection";
        public static final String OWN_ACCOUNT_CURRENCY_MISMATCH = "own_account_currency_mismatch";
        public static final String FAST_LIMIT_EXCEEDED = "fast_limit_exceeded";
        public static final String FAST_RECEIVER_NOT_PARTICIPANT = "fast_receiver_not_participant";
        public static final String FAST_RECEIVER_OUT_OF_SERVICE = "fast_receiver_out_of_service";
        public static final String FAST_PARTICIPANTS_UNKNOWN = "fast_participants_unknown";
        public static final String FAST_SENDER_IDENTITY_MISSING = "fast_sender_identity_missing";
        public static final String EFT_LARGE_AMOUNT_DESCRIPTION_REQUIRED = "eft_large_amount_description_required";
        public static final List<String> ALL = List.of(OWN_ACCOUNT_INTERNAL, OWN_ACCOUNT_OTHER_CONNECTION,
                OWN_ACCOUNT_CURRENCY_MISMATCH, FAST_LIMIT_EXCEEDED, FAST_RECEIVER_NOT_PARTICIPANT,
                FAST_RECEIVER_OUT_OF_SERVICE, FAST_PARTICIPANTS_UNKNOWN, FAST_SENDER_IDENTITY_MISSING,
                EFT_LARGE_AMOUNT_DESCRIPTION_REQUIRED);

        private TransferPreviewNote() {
        }
    }

    /** Where the transfer or exchange order was started. */
    public static final class TransferInitiatedVia {
        public static final String PANEL = "PANEL";
        public static final String API = "API";
        public static final List<String> ALL = List.of(PANEL, API);

        private TransferInitiatedVia() {
        }
    }

    /** Status of a currency exchange order. An order is created {@code SUBMITTED}. */
    public static final class FxOrderStatus {
        public static final String SUBMITTED = "SUBMITTED";
        public static final String COMPLETED = "COMPLETED";
        public static final String FAILED = "FAILED";
        public static final List<String> ALL = List.of(SUBMITTED, COMPLETED, FAILED);

        private FxOrderStatus() {
        }
    }

    /** Which amount of a quote you fixed: {@code SOURCE} (sell amount) or {@code TARGET} (buy amount). */
    public static final class FxRequestedSide {
        public static final String SOURCE = "SOURCE";
        public static final String TARGET = "TARGET";
        public static final List<String> ALL = List.of(SOURCE, TARGET);

        private FxRequestedSide() {
        }
    }

    /** Type of a POS transaction in the bank's records; the amount is positive, the direction comes from the type. */
    public static final class PosTransactionType {
        public static final String SALE = "SALE";
        public static final String INSTALLMENT_SALE = "INSTALLMENT_SALE";
        public static final String REFUND = "REFUND";
        public static final String VOID = "VOID";
        public static final String PREAUTH_CLOSE = "PREAUTH_CLOSE";
        public static final String BONUS_SALE = "BONUS_SALE";
        public static final String OTHER = "OTHER";
        public static final List<String> ALL = List.of(SALE, INSTALLMENT_SALE, REFUND, VOID, PREAUTH_CLOSE,
                BONUS_SALE, OTHER);

        private PosTransactionType() {
        }
    }

    /** Channel of a POS transaction: card present, e-commerce, mail/telephone order, or {@code UNKNOWN}. */
    public static final class PosChannel {
        public static final String CARD_PRESENT = "CARD_PRESENT";
        public static final String ECOMMERCE = "ECOMMERCE";
        public static final String MOTO = "MOTO";
        public static final String UNKNOWN = "UNKNOWN";
        public static final List<String> ALL = List.of(CARD_PRESENT, ECOMMERCE, MOTO, UNKNOWN);

        private PosChannel() {
        }
    }

    /**
     * Source of a POS transaction row: {@code DAILY} (intraday, provisional), {@code END_OF_DAY} (the bank's final
     * record), {@code FORWARD} (forward value date list).
     */
    public static final class PosTransactionSource {
        public static final String DAILY = "DAILY";
        public static final String END_OF_DAY = "END_OF_DAY";
        public static final String FORWARD = "FORWARD";
        public static final List<String> ALL = List.of(DAILY, END_OF_DAY, FORWARD);

        private PosTransactionSource() {
        }
    }

    /** POS account and terminal status. {@code MISSING}: not in the bank's latest list; the record is kept. */
    public static final class PosRecordStatus {
        public static final String ACTIVE = "ACTIVE";
        public static final String MISSING = "MISSING";
        public static final List<String> ALL = List.of(ACTIVE, MISSING);

        private PosRecordStatus() {
        }
    }

    /** End-of-day read status of one POS account day ({@link BankPosClient#getDaySummary}). */
    public static final class PosDayStatus {
        public static final String PENDING = "PENDING";
        public static final String COMPLETE = "COMPLETE";
        public static final String FAILED = "FAILED";
        public static final List<String> ALL = List.of(PENDING, COMPLETE, FAILED);

        private PosDayStatus() {
        }
    }
}
