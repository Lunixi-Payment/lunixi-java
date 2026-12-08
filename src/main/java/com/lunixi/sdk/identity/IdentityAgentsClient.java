package com.lunixi.sdk.identity;

import java.util.Map;

import com.lunixi.sdk.http.RoutePage;
import com.lunixi.sdk.internal.RouteRequest;

/**
 * Agent verification without a browser — {@code POST /api/v1/identity/agents/verify},
 * {@code client.identity().agents()}. Call it from your server with your API key.
 *
 * <p>The answer is evidence ({@code verificationId}, {@code snapshotId}, {@code surface}, {@code agent},
 * {@code mandateConsumption}, {@code proof}, {@code computedAt}, {@code expiresAt}, {@code replayed}; with
 * {@code reserve} also {@code mandateReservation}: {@code requested}, {@code performed}, {@code skippedReason},
 * {@code outcome}, {@code reservationId}, {@code expiresAt}, {@code reservationStatus}, {@code replayed},
 * {@code status}, {@code availableTotal}; with {@code action} also {@code action}), not an allow / deny decision,
 * and it does not start a payment: your own rule decides. An agent that could not be verified is an answer
 * ({@code agent.classification} {@code verification_failed} or {@code none}), not an exception. The signed evidence
 * ({@code proof.token}) is returned only for an asymmetric signature ({@code proof.verifiable} true).
 *
 * <p>The answer also carries {@code bodyBound}: true when the verified signature covers {@code content-digest} and
 * that header matches the {@code bodyDigest} you computed over the body you received (then
 * {@code bodyDigestAlgorithm} names the algorithm compared). When you chose an agent policy in the panel it carries
 * {@code recommendation} ({@code decision} {@code allow}, {@code deny} or {@code require_confirmation},
 * {@code reasonCodes}, {@code policy}, {@code policyVersion}; with {@code observe} also {@code wouldDecide} and
 * {@code wouldDecideReasonCodes}). The recommendation is advice about the agent's call: it never starts or stops a
 * payment, is not a fraud decision, and Lunixi does not act on it (a hold made by the call stays held until you
 * release it); your own rule still decides. When a debit or hold is attempted ({@code consume} / {@code reserve}),
 * {@code agent.mandate.userConfirmed} is true when the mandate itself was confirmed with a passkey when it was
 * created ({@code mandateUserConfirmed} of the debit / hold); that is not a confirmation of this use. Answers may
 * carry fields added later: keep what you do not know.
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

    /**
     * Confirms a hold made by {@link #verify} with {@code reserve(true)} once your tool succeeded
     * ({@code POST /api/v1/identity/agents/reservations/{reservationId}/commit}). The amount and the arguments digest
     * must be the ones the hold was made with.
     *
     * <p>The answer is {@code mandateId}, {@code reservationId}, {@code outcome} ({@code committed}, or why not:
     * {@code reservation_expired}, {@code reservation_released}, {@code amount_mismatch}, {@code arguments_mismatch},
     * {@code confirmation_required}, {@code confirmation_invalid}), {@code applied}, {@code replayed},
     * {@code reservationStatus}, {@code status}, {@code consumedTotal}, {@code consumedCount},
     * {@code availableTotal}, {@code userConfirmed} (always present: a verified confirmation is recorded on the
     * hold), and when they apply {@code confirmationRequired} (the hold needs the user's confirmation) and
     * {@code confirmationReason}
     * ({@link IdentityAgentValues#CONFIRMATION_REASON_CODES}). With {@code confirmation_required} or
     * {@code confirmation_invalid} the hold stays open: get a new challenge and commit again. A reservation that is not
     * found throws {@link com.lunixi.sdk.exception.LunixiApiException} with status 404 and code
     * {@link IdentityAgentValues.ErrorCode#RESERVATION_NOT_FOUND}.
     *
     * @param reservationId {@code mandateReservation.reservationId} (a UUID)
     * @param request       the idempotency key, and the amount and digest of the hold
     * @return the outcome ({@code data})
     */
    public Map<String, Object> commitReservation(String reservationId, IdentityAgentReservationCommit request) {
        Map<String, String> params = RouteRequest.params("reservationId", AgentRequest.reservationId(reservationId));
        Map<String, Object> body = AgentRequest.commitBody(request);
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("commitAgentReservation", params, null,
                body, null)));
    }

    /**
     * Records the user's passkey confirmation of an open hold before your tool runs
     * ({@code POST /api/v1/identity/agents/reservations/{reservationId}/confirm}). Lunixi verifies the assertion and
     * keeps it on the hold; the hold stays {@code reserved}, keeps its expiry and can still be released. A later
     * {@link #commitReservation} then needs no assertion. Get the challenge with
     * {@link #createReservationConfirmationChallenge(String)} first.
     *
     * <p>Same answer shape as {@link #commitReservation}; {@code outcome} is {@code confirmed}, or why not:
     * {@code confirmation_invalid} (with {@code confirmationReason}), {@code reservation_expired},
     * {@code reservation_committed}, {@code reservation_released}. A hold that is already confirmed answers
     * {@code confirmed} with {@code applied} false. {@code userConfirmed} is always present on commit, confirm and
     * release answers. A reservation that is not found throws {@link com.lunixi.sdk.exception.LunixiApiException}
     * with status 404 and code {@link IdentityAgentValues.ErrorCode#RESERVATION_NOT_FOUND}.
     *
     * @param reservationId  {@code mandateReservation.reservationId} (a UUID)
     * @param idempotencyKey 8-128 of {@code A-Z a-z 0-9 . _ : -}, sent in the body
     * @param confirmation   the passkey assertion (required)
     * @return the outcome ({@code data})
     */
    public Map<String, Object> confirmReservation(String reservationId, String idempotencyKey,
                                                  IdentityAgentConfirmation confirmation) {
        Map<String, String> params = RouteRequest.params("reservationId", AgentRequest.reservationId(reservationId));
        Map<String, Object> body = AgentRequest.confirmBody(idempotencyKey, confirmation);
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("confirmAgentReservation", params, null,
                body, null)));
    }

    /**
     * Gives a hold back when your tool failed or your own rule refused
     * ({@code POST /api/v1/identity/agents/reservations/{reservationId}/release}). A committed hold is never reversed
     * ({@code outcome} {@code reservation_committed}, {@code applied} false); an expired one was already given back
     * ({@code reservation_expired}). Same answer shape and not-found error as {@link #commitReservation}.
     *
     * @param reservationId  {@code mandateReservation.reservationId} (a UUID)
     * @param idempotencyKey 8-128 of {@code A-Z a-z 0-9 . _ : -}, sent in the body
     * @return the outcome ({@code data})
     */
    public Map<String, Object> releaseReservation(String reservationId, String idempotencyKey) {
        Map<String, String> params = RouteRequest.params("reservationId", AgentRequest.reservationId(reservationId));
        Map<String, Object> body = AgentRequest.releaseBody(idempotencyKey);
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("releaseAgentReservation", params, null,
                body, null)));
    }

    /**
     * A single-use challenge (5 minutes, never past the hold's expiry) for the user's confirmation of an open hold
     * ({@code POST /api/v1/identity/agents/reservations/{reservationId}/confirmation-challenge}). Run the passkey
     * prompt on your page with {@code challenge} (base64url, used as is), then send the assertion as
     * {@link IdentityAgentReservationCommit#confirmation(IdentityAgentConfirmation)}.
     *
     * <p>The answer is {@code challengeId}, {@code challenge}, {@code purpose} ({@code reservation_commit}),
     * {@code expiresAt}. A reservation that is not found throws {@link com.lunixi.sdk.exception.LunixiApiException}
     * with status 404 and code {@link IdentityAgentValues.ErrorCode#RESERVATION_NOT_FOUND}; one that is no longer
     * open, 409 {@link IdentityAgentValues.ErrorCode#RESERVATION_NOT_OPEN}.
     *
     * @param reservationId {@code mandateReservation.reservationId} (a UUID)
     * @return the challenge ({@code data})
     */
    public Map<String, Object> createReservationConfirmationChallenge(String reservationId) {
        Map<String, String> params = RouteRequest.params("reservationId", AgentRequest.reservationId(reservationId));
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("createAgentReservationConfirmationChallenge",
                params, null, null, null)));
    }

    /** @return the first page of verification records, newest first */
    public RoutePage listVerifications() {
        return listVerifications(null);
    }

    /**
     * The durable record of every agent verification, newest first (keyset). Send {@link RoutePage#nextCursor()}
     * back unchanged as the cursor. A record carries {@code verificationId}, {@code snapshotId}, {@code surface},
     * {@code createdAt}, {@code computedAt}, {@code classification}, {@code declaredBy}, {@code verificationOutcome},
     * {@code verificationPath}, {@code agent} ({@code issuerId}, {@code actorId}, {@code keyId}, {@code family}),
     * {@code reasonCodes}, {@code proofPresent}, {@code signatureVerified}, {@code replayProtected},
     * {@code bodyBound}, {@code bodyDigestAlgorithm}, {@code toolName}, {@code productContext}, {@code action},
     * {@code argumentsDigest}, {@code amount}, {@code currency}, {@code mandate}, {@code consumption},
     * {@code reservation}, {@code recommendation} ({@code null} without a policy) and {@code subjectErased}. No
     * signature, customer reference or body is kept.
     *
     * @param filter the filters, or {@code null}
     * @return one page of verification records
     */
    public RoutePage listVerifications(IdentityAgentVerificationFilter filter) {
        Map<String, Object> query = AgentRequest.verificationListQuery(filter);
        return new RoutePage(AgentRequest.rejectFailure(routes.send("listAgentVerifications", Map.of(), query, null,
                null)));
    }

    /**
     * One verification record (see {@link #listVerifications(IdentityAgentVerificationFilter)}). A record that is not
     * found throws {@link com.lunixi.sdk.exception.LunixiApiException} with status 404 and code
     * {@link IdentityAgentValues.ErrorCode#VERIFICATION_NOT_FOUND}.
     *
     * @param verificationId {@code verificationId} of a verify answer ({@code agv_} and 32 lowercase hex)
     * @return the record ({@code data})
     */
    public Map<String, Object> getVerification(String verificationId) {
        Map<String, String> params = RouteRequest.params("verificationId",
                AgentRequest.verificationId(verificationId));
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("getAgentVerification", params, null, null,
                null)));
    }

    /**
     * The agent policy chosen in the panel and its recent changes: {@code policy} ({@code preset}, {@code version},
     * {@code changedBy}, {@code changedAt}; {@code null} when none was chosen, and verify answers then carry no
     * recommendation) and {@code history}, newest first. Read only: the policy is changed in the panel.
     *
     * @return the policy ({@code data})
     */
    public Map<String, Object> getPolicy() {
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("getAgentPolicy", Map.of(), null, null,
                null)));
    }

    /**
     * The {@code Content-Digest} (RFC 9530) of a request body, for
     * {@link IdentityAgentHttpSignature#bodyDigest(String)}: {@code sha-256=:} and the standard base64 (with padding)
     * of the SHA-256 of the bytes, then {@code :}. Hash the bytes exactly as they arrived.
     *
     * @param body the raw body bytes
     * @return {@code sha-256=:<base64>:}
     */
    public static String contentDigest(byte[] body) {
        return AgentRequest.contentDigest(body);
    }

    /**
     * {@link #contentDigest(byte[])} of the UTF-8 bytes of the text.
     *
     * @param body the body as text
     * @return {@code sha-256=:<base64>:}
     */
    public static String contentDigest(String body) {
        return AgentRequest.contentDigest(body);
    }

    /**
     * The digest of a tool call's arguments for {@code argumentsDigest} of {@link #verify} and
     * {@link #commitReservation}: {@code "sha256:"} and the lowercase hex SHA-256 of the canonical JSON (RFC 8785,
     * integers only) of the value. Object members are sorted by key, so the order you build them in does not matter.
     *
     * @param value a {@link Map} with string keys, a {@link java.util.Collection} or array, a {@link String}, a
     *              {@link Boolean}, {@code null}, or an integer from -9007199254740991 to 9007199254740991
     * @return {@code sha256:} and 64 lowercase hex characters
     * @throws com.lunixi.sdk.exception.ConfigurationException for a fractional number, a number outside that range,
     *                                                         NaN / infinity or another type (a whole
     *                                                         {@code Double} or {@code BigDecimal} such as
     *                                                         {@code 1.0} is the integer {@code 1}): pass amounts
     *                                                         and decimals as strings
     */
    public static String argumentsDigest(Object value) {
        return AgentArgumentsDigest.digest(value);
    }
}
