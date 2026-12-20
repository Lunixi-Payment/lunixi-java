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
     *     {@code displayMetadata}, {@code refereeRewardQuantity}, {@code bonusQuantity}, {@code tierEveryN}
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
     *     {@code paidRewardOnReversal}, {@code rewardType}, {@code rewardOptions}, {@code variants}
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
     *     {@code rewardConfig}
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
     *     {@code rewardConfig}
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
     * Replaces what the customer sees (displayMetadata) ({@code PUT /wallet/campaigns/:campaignId/display}).
     *
     * @param campaignId the campaign id
     * @param request {@code displayMetadata}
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
}
