package com.lunixi.sdk.identity;

import java.util.Map;

import com.lunixi.sdk.http.RoutePage;
import com.lunixi.sdk.internal.RouteRequest;

/**
 * User confirmation keys — {@code /api/v1/identity/agent-confirmation-keys},
 * {@code client.identity().agentConfirmationKeys()}. Call it from your server with your API key.
 *
 * <p>The user creates a passkey on your domain (the registration ceremony runs on your page); you register its public
 * key here. Afterwards the user's confirmation of an agent mandate
 * ({@link IdentityAgentMandatesClient#createConfirmationChallenge}) or of a held amount
 * ({@link IdentityAgentsClient#createReservationConfirmationChallenge}) is verified against it. A key is returned as
 * {@code id}, {@code status} ({@link IdentityAgentValues#CONFIRMATION_KEY_STATUSES}), {@code subject}
 * ({@code type}, {@code hash}), {@code credentialIdHash}, {@code algorithm}, {@code rpId}, {@code createdBy},
 * {@code createdAt}, {@code lastUsedAt}, {@code revokedAt}; neither the public key nor the raw credential id is
 * returned. After the customer's data is erased, {@code subject.hash} and {@code credentialIdHash} are {@code null}
 * and the key is revoked.
 */
public final class IdentityAgentConfirmationKeysClient {

    private final RouteRequest routes;

    IdentityAgentConfirmationKeysClient(RouteRequest routes) {
        this.routes = routes;
    }

    /**
     * Registers a passkey's public key. The gateway answers 400
     * {@link IdentityAgentValues.ErrorCode#CONFIRMATION_KEY_RP_ID_NOT_REGISTERED} when {@code rpId} is not one of your
     * registered domains and 409 {@link IdentityAgentValues.ErrorCode#CONFIRMATION_KEY_ALREADY_REGISTERED} when the
     * credential is already an active key.
     *
     * @param request the key
     * @return the registered key ({@code data})
     */
    public Map<String, Object> register(IdentityAgentConfirmationKeyRequest request) {
        Map<String, Object> body = AgentRequest.confirmationKeyBody(request);
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("registerAgentConfirmationKey", Map.of(),
                null, body, null)));
    }

    /**
     * One page of a customer's keys, newest first (keyset). Send {@link RoutePage#nextCursor()} back unchanged as the
     * cursor.
     *
     * @param filter the customer, and {@code status}, {@code limit} (1-100), {@code cursor}
     * @return one page of keys
     */
    public RoutePage list(IdentityAgentConfirmationKeyFilter filter) {
        Map<String, Object> body = AgentRequest.confirmationKeyQueryBody(filter);
        return new RoutePage(AgentRequest.rejectFailure(routes.send("listAgentConfirmationKeys", Map.of(), null, body,
                null)));
    }

    /**
     * Revokes a key; revoking a revoked key returns it unchanged. A revoked key verifies nothing. A key that does not
     * exist or belongs to another merchant throws {@link com.lunixi.sdk.exception.LunixiApiException} with status 404
     * and code {@link IdentityAgentValues.ErrorCode#CONFIRMATION_KEY_NOT_FOUND}.
     *
     * @param keyId the key UUID ({@code id})
     * @return the key ({@code data})
     */
    public Map<String, Object> revoke(String keyId) {
        Map<String, String> params = RouteRequest.params("keyId", AgentRequest.uuid(keyId, "keyId"));
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("revokeAgentConfirmationKey", params, null,
                null, null)));
    }
}
