package com.lunixi.sdk.fraud;

import java.util.Map;

import com.lunixi.sdk.exception.ConfigurationException;
import com.lunixi.sdk.http.Envelope;
import com.lunixi.sdk.internal.ApiClient;
import com.lunixi.sdk.internal.RequestOptions;

/**
 * UK APP reimbursement claims.
 *
 * <pre>
 * ukClaims().open(claim, actorId)   POST /api/v1/fraud/uk-claims
 * </pre>
 *
 * <p>Opening a claim is the only claim action available with an API key; the assessment, approval, milestones and
 * clock stops are done in the panel.
 */
public final class FraudUkClaimsClient {

    private final ApiClient api;
    private final String basePath;

    FraudUkClaimsClient(ApiClient api, String basePath) {
        this.api = api;
        this.basePath = basePath;
    }

    /**
     * Records a UK APP reimbursement claim and returns the claim view ({@code id}, {@code caseId}, {@code regime},
     * {@code claimState}, {@code amounts}, {@code deadlines}, {@code deadlineAlerts}, {@code channel: "api"}).
     *
     * <p>{@code actorId} is sent as {@code X-Actor-Id}: the analyst recording the claim. It is required with an API
     * key and is stored as your declaration. Sending the same {@code externalClaimRef} again returns the existing
     * claim.
     *
     * <p>The body is checked before sending: an unknown field (see {@link UkClaimValues#CLAIM_FIELDS} and
     * {@link UkClaimValues#PAYMENT_FIELDS}), a numeric amount (amounts are minor-unit strings such as
     * {@code "250000"}), a currency other than {@code GBP}, or a {@code payments} list outside 1–200 entries is
     * refused. {@code merchantId} and {@code tenantId} are never accepted: the account comes from your credential.
     *
     * @param claim   the claim body
     * @param actorId the analyst recording the claim (1–64 characters of letters, digits and {@code . _ @ + -})
     * @return the claim view
     * @throws ConfigurationException when the actor id or the body is invalid; nothing is sent
     */
    public Map<String, Object> open(Map<String, ?> claim, String actorId) {
        String actor = UkClaimRequest.actorId(actorId);
        Map<String, ?> body = UkClaimRequest.body(claim);
        Map<String, Object> response = api.request("POST", basePath + "/uk-claims", body,
                RequestOptions.builder().actorId(actor).build());
        return Envelope.data(response);
    }
}
