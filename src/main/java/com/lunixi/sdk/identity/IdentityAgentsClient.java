package com.lunixi.sdk.identity;

import java.util.Map;

import com.lunixi.sdk.internal.RouteRequest;

/**
 * Agent verification without a browser — {@code POST /api/v1/identity/agents/verify},
 * {@code client.identity().agents()}. Call it from your server with your API key.
 *
 * <p>The answer is evidence ({@code verificationId}, {@code snapshotId}, {@code surface}, {@code agent},
 * {@code mandateConsumption}, {@code proof}, {@code computedAt}, {@code expiresAt}, {@code replayed}), not an allow /
 * deny decision, and it does not start a payment: your own rule decides. An agent that could not be verified is an
 * answer ({@code agent.classification} {@code verification_failed} or {@code none}), not an exception. The signed
 * evidence ({@code proof.token}) is returned only for an asymmetric signature ({@code proof.verifiable} true).
 */
public final class IdentityAgentsClient {

    private final RouteRequest routes;

    IdentityAgentsClient(RouteRequest routes) {
        this.routes = routes;
    }

    /**
     * Verifies the agent proof that reached your server and checks (optionally debits) an agent mandate. Every rule
     * of the gateway is checked before sending and fails with a {@link com.lunixi.sdk.exception.ConfigurationException}
     * naming the field, never its value. Gateway refusals (400, 409
     * {@code identity.agent_verify.idempotency_conflict}, 503) throw
     * {@link com.lunixi.sdk.exception.LunixiApiException}; codes are in {@link IdentityAgentValues.ErrorCode}.
     *
     * @param request the verification request
     * @return the evidence ({@code data})
     */
    public Map<String, Object> verify(IdentityAgentVerifyRequest request) {
        Map<String, Object> body = AgentRequest.verifyBody(request);
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("verifyAgent", Map.of(), null, body, null)));
    }
}
