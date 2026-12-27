package com.lunixi.sdk.wallet;

import java.util.Map;

import com.lunixi.sdk.http.Envelope;
import com.lunixi.sdk.internal.CursorPages;

/** End users of a wallet program ({@code client.wallet().endUsers()}). */
public final class WalletEndUsers {

    private final WalletInvoker invoker;

    WalletEndUsers(WalletInvoker invoker) {
        this.invoker = invoker;
    }

    /**
     * Creates an end user and their default wallet ({@code POST /wallet/end-users}). {@code phone} is required for
     * PERSONAL; a BUSINESS end user may be opened without it, then {@code externalCustomerId} is required,
     * {@code phoneMasked} is null and the wallet cannot be found by phone.
     *
     * @param request        {@code programId}, {@code accountType} ({@link WalletValues.AccountType}), {@code phone};
     *                       optional {@code externalCustomerId}, {@code kycRef}, {@code kycLevelCache},
     *                       {@code displayName}, {@code corporateAccountId}, {@code defaultCurrency}
     * @param idempotencyKey required; reuse it when retrying
     * @return the end user ({@code data})
     */
    public Map<String, Object> create(Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(invoker.call("createEndUser", Map.of(), null, request, idempotencyKey));
    }

    /** @return the first page of end users */
    public WalletPage list() {
        return list(Map.of());
    }

    /**
     * End users ({@code GET /wallet/end-users}). Filters: {@code programId}, {@code accountType}, {@code status},
     * {@code corporateAccountId}, {@code merchantCategoryState}, {@code limit}, {@code cursor}.
     *
     * @param filters the filters
     * @return the page
     */
    public WalletPage list(Map<String, ?> filters) {
        return new WalletPage(invoker.call("listEndUsers", Map.of(), filters, null, null));
    }

    /** Every end user matching the filters, following the cursors. */
    public Iterable<Map<String, Object>> iterate(Map<String, ?> filters) {
        return CursorPages.iterate(filters, this::list, WalletPage::items, page -> page.nextCursor().orElse(null));
    }

    /** @return one end user ({@code GET /wallet/end-users/{endUserId}}) */
    public Map<String, Object> get(String endUserId) {
        return Envelope.data(invoker.call("getEndUser", WalletInvoker.path("endUserId", endUserId)));
    }

    /** Finds an end user by the merchant's own customer id. */
    public Map<String, Object> getByExternalId(String externalCustomerId) {
        return getByExternalId(externalCustomerId, null);
    }

    /**
     * Finds an end user by the merchant's own customer id ({@code GET /wallet/end-users/by-external/{id}}).
     *
     * @param externalCustomerId your customer id
     * @param programId          narrows the search to one program, or {@code null}
     * @return the end user ({@code data})
     */
    public Map<String, Object> getByExternalId(String externalCustomerId, String programId) {
        return Envelope.data(invoker.call("getEndUserByExternalId",
                WalletInvoker.path("externalCustomerId", externalCustomerId), WalletInvoker.compact("programId",
                        programId), null, null));
    }

    /** Same as {@link #freeze(String, Map, String)} without a reason. */
    public Map<String, Object> freeze(String endUserId, String idempotencyKey) {
        return freeze(endUserId, Map.of(), idempotencyKey);
    }

    /**
     * Freezes an end user ({@code POST /wallet/end-users/{endUserId}/freeze}).
     *
     * @param endUserId      the end user id
     * @param request        optional {@code reason}
     * @param idempotencyKey required
     * @return the end user ({@code data})
     */
    public Map<String, Object> freeze(String endUserId, Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(invoker.call("freezeEndUser", WalletInvoker.path("endUserId", endUserId), null, request,
                idempotencyKey));
    }

    /** Same as {@link #close(String, Map, String)} without a reason. */
    public Map<String, Object> close(String endUserId, String idempotencyKey) {
        return close(endUserId, Map.of(), idempotencyKey);
    }

    /**
     * Closes an end user ({@code POST /wallet/end-users/{endUserId}/close}). Every balance must be zero (409
     * {@code WALLET_BALANCE_NOT_ZERO}) and nothing may be pending (409 {@code WALLET_ENDUSER_PENDING_OPERATIONS});
     * pending rewards are taken back.
     *
     * @param endUserId      the end user id
     * @param request        optional {@code reason}
     * @param idempotencyKey required
     * @return the end user ({@code data})
     */
    public Map<String, Object> close(String endUserId, Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(invoker.call("closeEndUser", WalletInvoker.path("endUserId", endUserId), null, request,
                idempotencyKey));
    }

    /** Same as {@link #reopen(String, Map, String)} without fields. */
    public Map<String, Object> reopen(String endUserId, String idempotencyKey) {
        return reopen(endUserId, Map.of(), idempotencyKey);
    }

    /**
     * Reopens a CLOSED end user, a returning customer ({@code POST /wallet/end-users/{endUserId}/reopen}).
     * {@code externalCustomerId} links the customer's new number at your business (kept when omitted); when another
     * end user has it the gateway answers 409 {@code WALLET_ENDUSER_EXISTS} with {@code details}
     * {@code {endUserId, status, matchedBy}} (in {@code LunixiApiException.response()}).
     *
     * @param endUserId      the end user id
     * @param request        optional {@code reason}, {@code externalCustomerId}
     * @param idempotencyKey required
     * @return the end user ({@code data})
     */
    public Map<String, Object> reopen(String endUserId, Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(invoker.call("reopenEndUser", WalletInvoker.path("endUserId", endUserId), null, request,
                idempotencyKey));
    }

    /**
     * @return the balances of the end user's accounts ({@code GET …/balances}); each balance row carries
     *         {@code rewardScopes} ({@code [{amountMinor, categories[], merchantIds[], storeCodes[],
     *         earliestExpiresAt}]}, included in {@code rewardSpendableMinor}; empty: the reward is spendable on any
     *         payment)
     */
    public Map<String, Object> getBalances(String endUserId) {
        return Envelope.data(invoker.call("getBalances", WalletInvoker.path("endUserId", endUserId)));
    }

    /** @return the end user's KYC level ({@code GET …/kyc-level}) */
    public Map<String, Object> getKycLevel(String endUserId) {
        return Envelope.data(invoker.call("getKycLevel", WalletInvoker.path("endUserId", endUserId)));
    }

    /**
     * Records the KYC level from your own verification ({@code PUT …/kyc-level}, permission
     * {@code wallet:enduser:kyc-override}).
     *
     * @param endUserId      the end user id
     * @param request        {@code kycLevel} ({@link WalletValues.KycLevel}), {@code sourceRef} (your KYC session
     *                       id); optional {@code externalCustomerId}, {@code programId}, {@code reason},
     *                       {@code effectiveAt}, {@code expectedCurrentLevel}
     * @param idempotencyKey required
     * @return the KYC level ({@code data})
     */
    public Map<String, Object> updateKycLevel(String endUserId, Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(invoker.call("updateKycLevel", WalletInvoker.path("endUserId", endUserId), null,
                request, idempotencyKey));
    }

    /** @return the limit usage of every operation type */
    public Map<String, Object> getLimits(String endUserId) {
        return getLimits(endUserId, Map.of());
    }

    /**
     * Limit usage per operation type ({@code GET …/limits}).
     *
     * @param endUserId the end user id
     * @param filters   {@code operationType} and {@code currency} narrow the answer
     * @return the limits ({@code data})
     */
    public Map<String, Object> getLimits(String endUserId, Map<String, ?> filters) {
        return Envelope.data(invoker.call("getLimits", WalletInvoker.path("endUserId", endUserId), filters, null,
                null));
    }

    /**
     * Creates another wallet for the end user ({@code POST …/wallets}).
     *
     * @param endUserId      the end user id
     * @param request        optional {@code name}, {@code currencies}
     * @param idempotencyKey required
     * @return the wallet ({@code data})
     */
    public Map<String, Object> createWallet(String endUserId, Map<String, ?> request, String idempotencyKey) {
        return Envelope.data(invoker.call("createWallet", WalletInvoker.path("endUserId", endUserId), null, request,
                idempotencyKey));
    }

    /**
     * Starts saving a funding card for the end user ({@code POST …/funding-cards/setup}, permission
     * {@code wallet:enduser:manage}). Send the customer to {@code url} (valid 30 minutes); the result comes as
     * {@code wallet.funding_card.added} ({@code programId}, {@code endUserId}, {@code externalCustomerId},
     * {@code setupId}, {@code cardId}, {@code card}, {@code alreadySaved}, {@code occurredAt}) or
     * {@code wallet.funding_card.failed} ({@code reason}, {@link WalletValues.FundingCardFailureReason}). Same buyer /
     * billing rule as the card top-up (a missing field is 400 {@code payment.order.field_required}).
     *
     * @param endUserId      the end user id
     * @param request        {@code buyer}, {@code billingAddress}; optional {@code returnUrl} (https only, at most
     *                       2048, no fragment), {@code shippingAddress}
     * @param idempotencyKey required
     * @return {@code setupId}, {@code endUserId}, {@code status} ({@link WalletValues.FundingCardSetupStatus}),
     *         {@code url}, {@code expiresAt}, {@code cardId}, {@code card}, {@code alreadySaved},
     *         {@code failureReason}, {@code createdAt}, {@code completedAt} ({@code data})
     */
    public Map<String, Object> startFundingCardSetup(String endUserId, Map<String, ?> request,
                                                     String idempotencyKey) {
        return Envelope.data(invoker.call("startFundingCardSetup", WalletInvoker.path("endUserId", endUserId), null,
                request, idempotencyKey));
    }

    /**
     * A funding card setup ({@code GET …/funding-cards/setups/{setupId}}, permission {@code wallet:enduser:read}).
     *
     * @param endUserId the end user id
     * @param setupId   the setup id from {@link #startFundingCardSetup}
     * @return the setup, as {@link #startFundingCardSetup} returns it ({@code data})
     */
    public Map<String, Object> getFundingCardSetup(String endUserId, String setupId) {
        Map<String, String> path = WalletInvoker.path("endUserId", endUserId);
        path.put("setupId", setupId);
        return Envelope.data(invoker.call("getFundingCardSetup", path));
    }

    /**
     * The end user's saved funding cards ({@code GET …/funding-cards}, permission {@code wallet:enduser:read}).
     *
     * @param endUserId the end user id
     * @return {@code items} ({@code id}, {@code name}, {@code maskedNumber}, {@code lastFour}, {@code expireMonth},
     *         {@code expireYear}, {@code brand}, {@code bankName}, {@code createdAt}) and {@code cardStorageEnabled}
     *         ({@code data})
     */
    public Map<String, Object> listFundingCards(String endUserId) {
        return Envelope.data(invoker.call("listFundingCards", WalletInvoker.path("endUserId", endUserId)));
    }

    /**
     * Deletes a saved funding card ({@code DELETE …/funding-cards/{cardId}}, permission
     * {@code wallet:enduser:manage}).
     *
     * @param endUserId the end user id
     * @param cardId    the card id from {@link #listFundingCards}
     * @return {@code {deleted: true}} ({@code data})
     */
    public Map<String, Object> deleteFundingCard(String endUserId, String cardId) {
        Map<String, String> path = WalletInvoker.path("endUserId", endUserId);
        path.put("cardId", cardId);
        return Envelope.data(invoker.call("deleteFundingCard", path));
    }
}
