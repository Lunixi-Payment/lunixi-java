package com.lunixi.sdk.wallet;

import java.util.Map;

import com.lunixi.sdk.http.Envelope;

/**
 * Campaigns ({@code wallet:campaign:api}): templates, versions, status, display, business-funded budget and
 * reports. Reached as {@code client.wallet().campaigns()}.
 */
public final class WalletCampaigns {

    private final WalletInvoker invoker;

    WalletCampaigns(WalletInvoker invoker) {
        this.invoker = invoker;
    }

    /**
     * Ready campaign templates ({@code GET /wallet/campaign-templates}).
     *
     * @return the page
     */
    public WalletPage listTemplates() {
        return new WalletPage(invoker.call("listCampaignTemplates", Map.of()));
    }

    /**
     * Creates a campaign (and its first DRAFT version) from a template
     * ({@code POST /wallet/campaign-templates/campaigns}).
     *
     * @param request {@code templateKey}, {@code programId}, {@code name}, {@code asset}, {@code rewardQuantity};
     *     optional {@code eventTypeCode}, {@code minAmountMinor}, {@code rewardType}, {@code rewardOptions},
     *     {@code payerType}, {@code payerAccountRef}, {@code totalBudgetMinor}, {@code startsAt}, {@code endsAt},
     *     {@code displayMetadata}, {@code refereeRewardQuantity}, {@code bonusQuantity}, {@code tierEveryN},
     *     {@code basketMatch} ({@code {anyOf: {productCategory?, category1?, sku?, barcode?}, minLineAmount?,
     *     minQuantity?}}: NTH_ITEM_DISCOUNT, FIXED_PRICE and BUNDLE templates), {@code rewardBasketMatch} (the BUNDLE
     *     reward product). {@code rewardQuantity} is the bps for NTH_ITEM_DISCOUNT, the price of a group of 2 for
     *     FIXED_PRICE and the reward product's price for BUNDLE ({@code "0"}: free, BUNDLE only)
     * @return the answer ({@code data})
     */
    public Map<String, Object> createFromTemplate(Map<String, ?> request) {
        return Envelope.data(invoker.call("createCampaignFromTemplate", Map.of(), null, request, null));
    }

    /**
     * Campaigns ({@code GET /wallet/campaigns}).
     *
     * @param filters {@code programId}, {@code kind}
     * @return the page
     */
    public WalletPage list(Map<String, ?> filters) {
        return new WalletPage(invoker.call("listCampaigns", Map.of(), filters, null, null));
    }

    /** @return the first page without filters */
    public WalletPage list() {
        return list(Map.of());
    }

    /**
     * Creates a campaign with its first DRAFT version ({@code POST /wallet/campaigns}).
     *
     * @param request {@code programId}, {@code name}, {@code asset}; optional {@code payerType},
     *     {@code payerAccountRef}, {@code accrualTiming}, {@code accrualDelayDays}, {@code startsAt}, {@code endsAt},
     *     {@code stackable}, {@code priority}, {@code exclusiveGroup}, {@code perOperationCapMinor},
     *     {@code minTransactionAmountMinor}, {@code totalBudgetMinor}, {@code perUserCapMinor},
     *     {@code displayMetadata}, {@code ruleSet}, {@code calculatorType}, {@code calculatorParams}, {@code kind}, {@code rewardForm},
     *     {@code rewardTransferable}, {@code rewardExpiryDays}, {@code rewardConfig}, {@code rewardLimits},
     *     {@code reviewTimeoutHours}, {@code reviewTimeoutAction}, {@code budgetAlertPercent},
     *     {@code paidRewardOnReversal}, {@code rewardType}, {@code rewardOptions}, {@code variants},
     *     {@code rewardSpendScope} ({@code {categories?, merchants?, storeCodes?}}, SPENDABLE rewards only: the lists
     *     AND, the values in a list OR), {@code applyMode} ({@link WalletValues.CampaignApplyMode}),
     *     {@code redemptionChannel} ({@link WalletValues.CouponRedemptionChannel}, COUPON only, fixed at creation),
     *     {@code partnerName} (at most 80, required with PARTNER); {@code calculatorType}:
     *     {@link WalletValues.CampaignCalculatorType}
     * @return the answer ({@code data})
     */
    public Map<String, Object> create(Map<String, ?> request) {
        return Envelope.data(invoker.call("createCampaign", Map.of(), null, request, null));
    }

    /**
     * One campaign with its versions ({@code GET /wallet/campaigns/:campaignId}).
     *
     * @param campaignId the campaign id
     * @return the answer ({@code data})
     */
    public Map<String, Object> get(String campaignId) {
        return Envelope.data(invoker.call("getCampaign", WalletInvoker.path("campaignId", campaignId)));
    }

    /**
     * Copies a campaign as a new DRAFT ({@code POST /wallet/campaigns/:campaignId/copy}).
     *
     * @param campaignId the campaign id
     * @param request optional {@code name}, {@code startsAt}, {@code endsAt}
     * @return the answer ({@code data})
     */
    public Map<String, Object> copy(String campaignId, Map<String, ?> request) {
        return Envelope.data(invoker.call("copyCampaign",
                WalletInvoker.path("campaignId", campaignId), null, request, null));
    }

    /** Same as {@link #copy(String, Map)} with no fields. */
    public Map<String, Object> copy(String campaignId) {
        return copy(campaignId, Map.of());
    }

    /**
     * Adds a DRAFT version to a campaign ({@code POST /wallet/campaigns/:campaignId/versions}).
     *
     * @param campaignId the campaign id
     * @param request optional {@code ruleSet}, {@code calculatorType}, {@code calculatorParams},
     *     {@code rewardConfig}, {@code rewardSpendScope} (not carried over from the previous version),
     *     {@code applyMode}
     * @return the answer ({@code data})
     */
    public Map<String, Object> createVersion(String campaignId, Map<String, ?> request) {
        return Envelope.data(invoker.call("createCampaignVersion",
                WalletInvoker.path("campaignId", campaignId), null, request, null));
    }

    /** Same as {@link #createVersion(String, Map)} with no fields. */
    public Map<String, Object> createVersion(String campaignId) {
        return createVersion(campaignId, Map.of());
    }

    /**
     * Changes a DRAFT version ({@code PATCH /wallet/campaign-versions/:versionId}).
     *
     * @param versionId the version id
     * @param request optional {@code ruleSet}, {@code calculatorType}, {@code calculatorParams},
     *     {@code rewardConfig}, {@code rewardSpendScope} (left out: the draft's scope stays; {@code {}}: removed),
     *     {@code applyMode}
     * @return the answer ({@code data})
     */
    public Map<String, Object> updateVersion(String versionId, Map<String, ?> request) {
        return Envelope.data(invoker.call("updateCampaignVersion",
                WalletInvoker.path("versionId", versionId), null, request, null));
    }

    /** Same as {@link #updateVersion(String, Map)} with no fields. */
    public Map<String, Object> updateVersion(String versionId) {
        return updateVersion(versionId, Map.of());
    }

    /**
     * Submits a DRAFT version for approval (a different person approves it in the panel)
     * ({@code POST /wallet/campaign-versions/:versionId/submit}).
     *
     * @param versionId the version id
     * @return the answer ({@code data})
     */
    public Map<String, Object> submitVersion(String versionId) {
        return Envelope.data(invoker.call("submitCampaignVersion", WalletInvoker.path("versionId", versionId)));
    }

    /**
     * Pauses or ends a campaign (targetStatus PAUSED or ENDED) ({@code POST /wallet/campaigns/:campaignId/status}).
     *
     * @param campaignId the campaign id
     * @param request {@code targetStatus}
     * @return the answer ({@code data})
     */
    public Map<String, Object> setStatus(String campaignId, Map<String, ?> request) {
        return Envelope.data(invoker.call("setCampaignStatus",
                WalletInvoker.path("campaignId", campaignId), null, request, null));
    }

    /**
     * Resumes a paused campaign on its approved version, PAUSED to ACTIVE
     * ({@code POST /wallet/campaigns/:campaignId/resume}); not a new go-live, which stays four-eyes. Refused when the
     * end date has passed (409 {@code WALLET_CAMPAIGN_ENDS_AT_PASSED}) or the budget is used up (409
     * {@code WALLET_CAMPAIGN_BUDGET_EXHAUSTED}).
     *
     * @param campaignId the campaign id
     * @return the answer ({@code data})
     */
    public Map<String, Object> resume(String campaignId) {
        return Envelope.data(invoker.call("resumeCampaign", WalletInvoker.path("campaignId", campaignId)));
    }

    /**
     * Replaces what the customer sees (displayMetadata) ({@code PUT /wallet/campaigns/:campaignId/display}).
     *
     * @param campaignId the campaign id
     * @param request {@code displayMetadata}; besides the texts: {@code i18n.<lang>.terms[]} (at most 20 x 200),
     *     {@code banner} ({@code {enabled, order, imageUrl?}}), {@code actions} ({@code [{type, label?, url?}]}),
     *     {@code locations} ({@code [{name, address?}]}); 16 KB in all
     * @return the answer ({@code data})
     */
    public Map<String, Object> updateDisplay(String campaignId, Map<String, ?> request) {
        return Envelope.data(invoker.call("updateCampaignDisplay",
                WalletInvoker.path("campaignId", campaignId), null, request, null));
    }

    /**
     * Changes the reward type, reward options and variants
     * ({@code PUT /wallet/campaigns/:campaignId/engagement-settings}).
     *
     * @param campaignId the campaign id
     * @param request optional {@code rewardType}, {@code rewardOptions}, {@code variants}
     * @return the answer ({@code data})
     */
    public Map<String, Object> updateEngagementSettings(String campaignId, Map<String, ?> request) {
        return Envelope.data(invoker.call("updateCampaignEngagementSettings",
                WalletInvoker.path("campaignId", campaignId), null, request, null));
    }

    /** Same as {@link #updateEngagementSettings(String, Map)} with no fields. */
    public Map<String, Object> updateEngagementSettings(String campaignId) {
        return updateEngagementSettings(campaignId, Map.of());
    }

    /**
     * Turns payment-time use of a coupon campaign's coupons on or off, also on a live campaign
     * ({@code PUT /wallet/campaigns/:campaignId/coupon-payment}). Turning it on needs a cash reward and a named payer
     * account. The answer carries {@code campaign} and {@code couponPayment}.
     *
     * @param campaignId the campaign id
     * @param request {@code usableAtPayment} (boolean); optional {@code minPaymentAmountMinor} (positive integer
     *     string, only when on; omitted = no minimum)
     * @return the answer ({@code data})
     */
    public Map<String, Object> updateCouponPaymentSettings(String campaignId, Map<String, ?> request) {
        return Envelope.data(invoker.call("updateCampaignCouponPaymentSettings",
                WalletInvoker.path("campaignId", campaignId), null, request, null));
    }

    /**
     * Asks the funding business to approve a business-funded campaign with a one-time code (answer: masked target)
     * ({@code POST /wallet/campaign-versions/:versionId/sponsor-activation}).
     *
     * @param versionId the version id
     * @return the answer ({@code data})
     */
    public Map<String, Object> requestSponsorActivation(String versionId) {
        return Envelope.data(invoker.call("requestSponsorActivation", WalletInvoker.path("versionId", versionId)));
    }

    /**
     * Resends the business approval code ({@code POST /wallet/sponsor-requests/:requestId/resend}).
     *
     * @param requestId the request id
     * @return the answer ({@code data})
     */
    public Map<String, Object> resendSponsorCode(String requestId) {
        return Envelope.data(invoker.call("resendSponsorCode", WalletInvoker.path("requestId", requestId)));
    }

    /**
     * Confirms with the code the business received; the budget is held and the campaign goes live
     * ({@code POST /wallet/sponsor-requests/:requestId/confirm}).
     *
     * @param requestId the request id
     * @param request {@code code}
     * @return the answer ({@code data})
     */
    public Map<String, Object> confirmSponsorCode(String requestId, Map<String, ?> request) {
        return Envelope.data(invoker.call("confirmSponsorCode",
                WalletInvoker.path("requestId", requestId), null, request, null));
    }

    /**
     * Cancels a pending business approval ({@code POST /wallet/sponsor-requests/:requestId/cancel}).
     *
     * @param requestId the request id
     * @return the answer ({@code data})
     */
    public Map<String, Object> cancelSponsorRequest(String requestId) {
        return Envelope.data(invoker.call("cancelSponsorRequest", WalletInvoker.path("requestId", requestId)));
    }

    /**
     * The budget held from the business wallet and its usage
     * ({@code GET /wallet/campaigns/:campaignId/sponsor-budget}).
     *
     * @param campaignId the campaign id
     * @return the answer ({@code data})
     */
    public Map<String, Object> getSponsorBudget(String campaignId) {
        return Envelope.data(invoker.call("getSponsorBudget", WalletInvoker.path("campaignId", campaignId)));
    }

    /**
     * Raises the business-funded budget to newTotalBudgetMinor
     * ({@code POST /wallet/campaigns/:campaignId/sponsor-budget/increase}).
     *
     * @param campaignId the campaign id
     * @param request {@code newTotalBudgetMinor}
     * @return the answer ({@code data})
     */
    public Map<String, Object> increaseSponsorBudget(String campaignId, Map<String, ?> request) {
        return Envelope.data(invoker.call("increaseSponsorBudget",
                WalletInvoker.path("campaignId", campaignId), null, request, null));
    }

    /**
     * Lowers the business-funded budget to newTotalBudgetMinor
     * ({@code POST /wallet/campaigns/:campaignId/sponsor-budget/decrease}).
     *
     * @param campaignId the campaign id
     * @param request {@code newTotalBudgetMinor}
     * @return the answer ({@code data})
     */
    public Map<String, Object> decreaseSponsorBudget(String campaignId, Map<String, ?> request) {
        return Envelope.data(invoker.call("decreaseSponsorBudget",
                WalletInvoker.path("campaignId", campaignId), null, request, null));
    }

    /**
     * Engagement report of a campaign ({@code GET /wallet/campaigns/:campaignId/engagement-report}).
     *
     * @param campaignId the campaign id
     * @param filters {@code from}, {@code to}
     * @return the answer ({@code data})
     */
    public Map<String, Object> getEngagementReport(String campaignId, Map<String, ?> filters) {
        return Envelope.data(invoker.call("getCampaignEngagementReport",
                WalletInvoker.path("campaignId", campaignId), filters, null, null));
    }

    /** @return the answer without filters */
    public Map<String, Object> getEngagementReport(String campaignId) {
        return getEngagementReport(campaignId, Map.of());
    }

    /**
     * Requests a new total budget for a live campaign you fund yourself (not business-funded); another authorised
     * person approves it in the panel ({@code POST /wallet/campaigns/:campaignId/budget-changes}).
     *
     * @param campaignId the campaign id
     * @param request {@code newBudgetMinor} (positive integer string, not below spent + reserved), {@code reason}
     *                (3-400 characters)
     * @return the answer ({@code data}: {@code change})
     */
    public Map<String, Object> requestBudgetChange(String campaignId, Map<String, ?> request) {
        return Envelope.data(invoker.call("requestCampaignBudgetChange",
                WalletInvoker.path("campaignId", campaignId), null, request, null));
    }

    /**
     * Budget change requests of a campaign and their decisions, newest first
     * ({@code GET /wallet/campaigns/:campaignId/budget-changes}).
     *
     * @param campaignId the campaign id
     * @param filters {@code status} (PENDING, APPLIED, REJECTED, CANCELLED), {@code limit} (1-100, default 20)
     * @return the answer ({@code data}: {@code changes})
     */
    public Map<String, Object> listBudgetChanges(String campaignId, Map<String, ?> filters) {
        return Envelope.data(invoker.call("listCampaignBudgetChanges",
                WalletInvoker.path("campaignId", campaignId), filters, null, null));
    }

    /** @return the budget changes without filters */
    public Map<String, Object> listBudgetChanges(String campaignId) {
        return listBudgetChanges(campaignId, Map.of());
    }

    /**
     * The campaign announcement ({@code GET /wallet/campaigns/:campaignId/announcement}).
     *
     * @param campaignId the campaign id
     * @return the answer ({@code data}: {@code announcement}, null without one, and {@code editable})
     */
    public Map<String, Object> getAnnouncement(String campaignId) {
        return Envelope.data(invoker.call("getCampaignAnnouncement", WalletInvoker.path("campaignId", campaignId)));
    }

    /**
     * Saves the announcement sent once when the campaign first goes live; only before that
     * ({@code PUT /wallet/campaigns/:campaignId/announcement}).
     *
     * @param campaignId the campaign id
     * @param request {@code channels} (1-3 of IN_APP, EMAIL, SMS), {@code audience} (CAMPAIGN_ELIGIBLE or SEGMENT),
     *                {@code segmentId} (required with SEGMENT), {@code title} (1-160, one line), {@code body}
     *                (1-4000; at most 320 with SMS), optional {@code sendAt} (ISO 8601 with a time zone; sent at
     *                the later of first go-live and sendAt)
     * @return the answer ({@code data})
     */
    public Map<String, Object> setAnnouncement(String campaignId, Map<String, ?> request) {
        return Envelope.data(invoker.call("setCampaignAnnouncement",
                WalletInvoker.path("campaignId", campaignId), null, request, null));
    }

    /**
     * Removes the announcement; only before the campaign first goes live
     * ({@code DELETE /wallet/campaigns/:campaignId/announcement}).
     *
     * @param campaignId the campaign id
     * @return the answer ({@code data})
     */
    public Map<String, Object> removeAnnouncement(String campaignId) {
        return Envelope.data(invoker.call("removeCampaignAnnouncement", WalletInvoker.path("campaignId", campaignId)));
    }

    /**
     * How many consenting customers the announcement would reach now: {@code recipients}, {@code byChannel},
     * {@code scanned}, {@code capped}. Saves nothing ({@code POST /wallet/campaigns/:campaignId/announcement/preview}).
     *
     * @param campaignId the campaign id
     * @param request same fields as {@link #setAnnouncement}
     * @return the answer ({@code data})
     */
    public Map<String, Object> previewAnnouncement(String campaignId, Map<String, ?> request) {
        return Envelope.data(invoker.call("previewCampaignAnnouncement",
                WalletInvoker.path("campaignId", campaignId), null, request, null));
    }
}
