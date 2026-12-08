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
 *
 * <p>With {@link IdentityAgentVerifyRequest#include} the answer also names the trust layers ({@code trust}:
 * {@code publisher}, {@code session}, {@code bodyBound}, {@code userConfirmed}, {@code history}) and the facts about
 * the publisher ({@code agentHistory}). "Verified" is not the same as "trusted", and history is facts, not a score.
 * A refusal under a delegated mandate carries {@code refusedByMandateId}.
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
     * {@code confirmation_invalid} the hold stays open: get a new challenge and commit again. {@code currency},
     * {@code action}, {@code recipientRef} and {@code agentKeyId} are compared with the hold only when given
     * ({@code currency_mismatch}, {@code action_mismatch}, {@code recipient_mismatch}, {@code agent_key_mismatch}; the
     * hold stays open). A committed hold gets a transaction receipt ({@link #getReservationReceipt(String)}). A
     * reservation that is not found throws {@link com.lunixi.sdk.exception.LunixiApiException} with status 404 and code
     * {@link IdentityAgentValues.ErrorCode#RESERVATION_NOT_FOUND}.
     *
     * @param reservationId {@code mandateReservation.reservationId} (a UUID)
     * @param request       the idempotency key, the amount and digest of the hold, and the binding fields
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
     * {@link #createReservationConfirmationChallenge(String, String)} without a recipient: the statement then has no
     * {@code recipient}.
     *
     * @param reservationId {@code mandateReservation.reservationId} (a UUID)
     * @return the challenge ({@code data})
     */
    public Map<String, Object> createReservationConfirmationChallenge(String reservationId) {
        return createReservationConfirmationChallenge(reservationId, null);
    }

    /**
     * A single-use challenge (5 minutes, never past the hold's expiry) for the user's confirmation of an open hold
     * ({@code POST /api/v1/identity/agents/reservations/{reservationId}/confirmation-challenge}). The challenge is
     * derived from the transaction: check the answer with {@link #verifyConfirmationChallenge(Map)}, show
     * {@code statement} to the user exactly as returned, and only then run the passkey prompt on your page with
     * {@code challenge} (base64url, used as is). Send the assertion to {@link #confirmReservation} or as
     * {@link IdentityAgentReservationCommit#confirmation(IdentityAgentConfirmation)}.
     *
     * <p>The answer is {@code challengeId}, {@code challenge}, {@code purpose} ({@code reservation_commit}),
     * {@code expiresAt}, {@code serverNonce} (32 bytes, base64url), {@code contextDigest} (lowercase hex SHA-256 of the
     * canonical JSON of {@code context}), {@code context} ({@code typ}, {@code v}, {@code mandateId},
     * {@code reservationId}, {@code action}, {@code amount}, {@code currency}, {@code recipientHash} when the hold has
     * a recipient, {@code argumentsDigest}, {@code agentIssuerId}, {@code agentKeyId}, {@code expiresAt}) and
     * {@code statement} ({@code action}, {@code amount}, {@code currency}, {@code recipient} when you sent one,
     * {@code agentPublisher}). A reservation that is not found throws
     * {@link com.lunixi.sdk.exception.LunixiApiException} with status 404 and code
     * {@link IdentityAgentValues.ErrorCode#RESERVATION_NOT_FOUND}; one that is no longer open, 409
     * {@link IdentityAgentValues.ErrorCode#RESERVATION_NOT_OPEN}.
     *
     * @param reservationId    {@code mandateReservation.reservationId} (a UUID)
     * @param recipientDisplay the recipient as you will show it, masked by you ({@code TR** **** **** **** **** **26}):
     *                         at most 128 characters, not blank, no control characters, at most 6 digits; sent as
     *                         given (the server trims it), returned in {@code statement.recipient} and not stored.
     *                         {@code null} sends no body
     * @return the challenge ({@code data})
     */
    public Map<String, Object> createReservationConfirmationChallenge(String reservationId, String recipientDisplay) {
        Map<String, String> params = RouteRequest.params("reservationId", AgentRequest.reservationId(reservationId));
        Map<String, Object> body = AgentRequest.challengeBody(recipientDisplay);
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("createAgentReservationConfirmationChallenge",
                params, null, body, null)));
    }

    /**
     * The transaction receipt of a committed hold
     * ({@code GET /api/v1/identity/agents/reservations/{reservationId}/receipt}): {@code reservationId},
     * {@code mandateId}, {@code receipt} (the agent verification with {@code verificationId}, {@code bodyBound} and the
     * signature digest; the hold; the user's confirmation with the credential hash, challenge, context and statement
     * digests; the commit time; {@code null} after the customer's data was erased), {@code receiptDigest} (SHA-256 of
     * the canonical JSON of {@code receipt}), {@code signingAlg}, {@code verifiable}, {@code receiptJws} and
     * {@code signingKid} (only when {@code verifiable}), {@code createdAt} and {@code subjectErasedAt} (only after an
     * erasure). A reservation that is not found throws {@link com.lunixi.sdk.exception.LunixiApiException} with
     * status 404 and code {@link IdentityAgentValues.ErrorCode#RESERVATION_NOT_FOUND}; one without a receipt (not
     * committed), 404 {@link IdentityAgentValues.ErrorCode#RECEIPT_NOT_FOUND}.
     *
     * @param reservationId {@code mandateReservation.reservationId} (a UUID)
     * @return the receipt ({@code data})
     */
    public Map<String, Object> getReservationReceipt(String reservationId) {
        Map<String, String> params = RouteRequest.params("reservationId", AgentRequest.reservationId(reservationId));
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("getAgentReservationReceipt", params, null,
                null, null)));
    }

    /**
     * Whether a reservation challenge (the answer of {@link #createReservationConfirmationChallenge(String, String)})
     * is consistent: {@code challenge} is {@code base64url(SHA-256(serverNonce bytes ‖ contextDigest bytes))} of the
     * digest of {@code context}, and {@code contextDigest}, when present, is that digest (the lowercase hex SHA-256 of
     * the canonical JSON of {@code context}); both compared in constant time. Anything malformed, a context whose
     * {@code typ} is not {@code agent_confirmation_context}, whose {@code v} is not 1 or with a member other than
     * {@code v} that is not a string or null, or an answer without {@code serverNonce} / {@code context} (a challenge
     * that is not derived) answers {@code false}. It does not check that the context is the transaction you expect:
     * compare {@code context} with your own record before showing the statement. No request is sent.
     *
     * @param answer the challenge answer, as returned
     * @return {@code true} when the challenge is derived from the context
     * @throws com.lunixi.sdk.exception.ConfigurationException when {@code answer} is {@code null}
     */
    public static boolean verifyConfirmationChallenge(Map<String, ?> answer) {
        return AgentConfirmationChallenge.verify(answer);
    }

    /**
     * {@code contextDigest} of a confirmation context: the lowercase hex SHA-256 of its canonical JSON.
     *
     * @param context the {@code context} of the challenge answer
     * @return 64 lowercase hex characters
     * @throws com.lunixi.sdk.exception.ConfigurationException when {@code context} is {@code null} or holds a value
     *                                                         canonical JSON cannot encode
     */
    public static String confirmationContextDigest(Map<String, ?> context) {
        return AgentConfirmationChallenge.contextDigest(context);
    }

    /**
     * The {@code challenge} derived from a server nonce and a context digest:
     * {@code base64url(SHA-256(serverNonce bytes ‖ contextDigest bytes))} without padding.
     *
     * @param serverNonce   the base64url of 32 bytes
     * @param contextDigest 64 lowercase hex characters
     * @return the challenge (43 base64url characters)
     * @throws com.lunixi.sdk.exception.ConfigurationException for a malformed input (the message never carries it)
     */
    public static String deriveConfirmationChallenge(String serverNonce, String contextDigest) {
        return AgentConfirmationChallenge.derive(serverNonce, contextDigest);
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
     * Opens an agent session ({@code POST /api/v1/identity/agents/sessions}): the agent logs in with the user's
     * mandate instead of the user's password. The proof is verified as in {@link #verify}, the mandate must allow
     * {@code auth.login} (a mandate created before action catalog version 2 cannot open sessions) and one login is
     * debited; the session is bound to the mandate, the customer and the agent (publisher and signing key).
     *
     * <p>The answer is the evidence of {@link #verify} plus {@code session}: {@code {opened: true, id, mandateId,
     * token, tokenReturned, expiresAt, idleExpiresAt}} or {@code {opened: false, reason}}. Gate on
     * {@code session.opened}, not on the HTTP status. The token is returned once: keep it on your server (never in a
     * URL or a log); a replay with the same idempotency key returns the same session id without {@code token}
     * ({@code tokenReturned} false, top-level {@code replayed} true). At most 10 open sessions per mandate
     * ({@code session_limit}). Evidence only: whether to let the agent in is your decision.
     *
     * @param request the login request
     * @return the evidence and the session ({@code data})
     */
    public Map<String, Object> openSession(IdentityAgentSessionOpenRequest request) {
        Map<String, Object> body = AgentRequest.sessionOpenBody(request);
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("openAgentSession", Map.of(), null, body,
                null)));
    }

    /**
     * {@link #introspectSession(String, IdentityAgentHttpSignature)} without a proof: no {@code binding} in the
     * answer.
     *
     * @param sessionToken the token the agent presented
     * @return the session state ({@code data})
     */
    public Map<String, Object> introspectSession(String sessionToken) {
        return introspectSession(sessionToken, null);
    }

    /**
     * Whether a session token is still valid and, with the signature of the agent's current call, whether that agent
     * opened it ({@code POST /api/v1/identity/agents/sessions/introspect}). The answer is {@code session}
     * ({@code status}: {@link IdentityAgentValues#SESSION_LOOKUP_STATUSES}; {@code id}, {@code mandateId},
     * {@code expiresAt}, {@code idleExpiresAt}, {@code endReason}, and {@code binding}
     * ({@link IdentityAgentValues#SESSION_BINDINGS}) only with a proof), {@code recommendation} when you chose a
     * policy, and {@code checkedAt}. Allow the call only for {@code active} (and {@code matched} when you sent a
     * proof). An unknown token and another merchant's token both answer {@code not_found}. An active session's idle
     * timeout is renewed; an ended or expired one is never revived. The token travels in the body and never appears
     * in an exception.
     *
     * @param sessionToken  the token the agent presented ({@code ags_} and 43 base64url characters)
     * @param httpSignature the forwarded signature of the agent's current call, or {@code null}
     * @return the session state ({@code data})
     */
    public Map<String, Object> introspectSession(String sessionToken, IdentityAgentHttpSignature httpSignature) {
        Map<String, Object> body = AgentRequest.sessionIntrospectBody(sessionToken, httpSignature);
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("introspectAgentSession", Map.of(), null,
                body, null)));
    }

    /**
     * {@link #refreshSession(String, String, Integer)} with the life given at opening.
     *
     * @param sessionId      the session UUID ({@code session.id})
     * @param idempotencyKey 8-128 of {@code A-Z a-z 0-9 . _ : -}, sent in the body
     * @return the outcome ({@code data})
     */
    public Map<String, Object> refreshSession(String sessionId, String idempotencyKey) {
        return refreshSession(sessionId, idempotencyKey, null);
    }

    /**
     * Extends an active session within the mandate's validity
     * ({@code POST /api/v1/identity/agents/sessions/{sessionId}/refresh}); the token does not change. The mandate must
     * allow {@code auth.token_refresh} (one use is debited). The answer is {@code refreshed}, {@code replayed},
     * {@code reason} when not refreshed ({@code session_not_active} or a mandate reason) and {@code session} (the
     * session view, never the token). A session that is not found throws
     * {@link com.lunixi.sdk.exception.LunixiApiException} with status 404.
     *
     * @param sessionId      the session UUID ({@code session.id})
     * @param idempotencyKey 8-128 of {@code A-Z a-z 0-9 . _ : -}, sent in the body
     * @param ttlSeconds     the new life, 60-86400 seconds, or {@code null} for the life given at opening
     * @return the outcome ({@code data})
     */
    public Map<String, Object> refreshSession(String sessionId, String idempotencyKey, Integer ttlSeconds) {
        Map<String, String> params = RouteRequest.params("sessionId", AgentRequest.sessionId(sessionId));
        Map<String, Object> body = AgentRequest.sessionRefreshBody(idempotencyKey, ttlSeconds);
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("refreshAgentSession", params, null, body,
                null)));
    }

    /**
     * {@link #endSession(String, String)} with {@code logout}.
     *
     * @param sessionId the session UUID ({@code session.id})
     * @return the outcome ({@code data})
     */
    public Map<String, Object> endSession(String sessionId) {
        return endSession(sessionId, null);
    }

    /**
     * Ends a session at once ({@code POST /api/v1/identity/agents/sessions/{sessionId}/end}). Idempotent: an already
     * ended or expired session answers {@code ended} false. The answer is {@code ended} and {@code session}. A session
     * that is not found throws {@link com.lunixi.sdk.exception.LunixiApiException} with status 404.
     *
     * @param sessionId the session UUID ({@code session.id})
     * @param endReason {@code logout} or {@code ended_by_merchant}
     *                  ({@link IdentityAgentValues#SESSION_REQUESTED_END_REASONS}), or {@code null} (logout)
     * @return the outcome ({@code data})
     */
    public Map<String, Object> endSession(String sessionId, String endReason) {
        Map<String, String> params = RouteRequest.params("sessionId", AgentRequest.sessionId(sessionId));
        Map<String, Object> body = AgentRequest.sessionEndBody(endReason);
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("endAgentSession", params, null, body,
                null)));
    }

    /**
     * The agent emergency stop ({@code GET /api/v1/identity/agents/policy/emergency-stop}).
     *
     * @return {@code suspended}, {@code version}, {@code changedBy}, {@code changedAt}, {@code reason} (of the last
     *         change; {@code null} when never changed) and {@code history} (recent changes, newest first)
     */
    public Map<String, Object> getEmergencyStop() {
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("getAgentEmergencyStop", Map.of(), null, null,
                null)));
    }

    /**
     * Turns the agent emergency stop on or off ({@code PUT /api/v1/identity/agents/policy/emergency-stop}). While it is
     * on, no agent debit, hold, confirmation, commit, session opening or session refresh happens (reason
     * {@code agent_operations_suspended}); {@link #verify} still returns evidence and, with an agent policy, recommends
     * {@code deny}. Ending sessions, revoking mandates and releasing holds keep working. Setting the current state
     * again changes nothing ({@code changed: false}).
     *
     * @param suspended true to stop agent operations, false to resume them
     * @param reason    required when {@code suspended} is true (at most 256 characters, not blank); otherwise optional
     * @return {@code changed} and the stop as {@link #getEmergencyStop()} returns it
     */
    public Map<String, Object> setEmergencyStop(boolean suspended, String reason) {
        Map<String, Object> body = AgentRequest.emergencyStopBody(suspended, reason);
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("setAgentEmergencyStop", Map.of(), null, body,
                null)));
    }

    /**
     * @param issuerId an agent publisher registered for your account
     * @return its history, see {@link #getIssuerHistory(String, String)}
     */
    public Map<String, Object> getIssuerHistory(String issuerId) {
        return getIssuerHistory(issuerId, null);
    }

    /**
     * Facts about one agent publisher registered for your account
     * ({@code GET /api/v1/identity/agents/issuers/{issuerId}/history}; the issuer id is percent-encoded): facts, not a
     * score. A publisher that is not registered throws {@link com.lunixi.sdk.exception.LunixiApiException} with status
     * 404 and code {@link IdentityAgentValues.ErrorCode#HISTORY_ISSUER_NOT_FOUND}.
     *
     * @param issuerId an agent publisher (1-128 of {@code A-Z a-z 0-9 . _ : / @ -})
     * @param keyId    one signing key of the publisher (same format), or {@code null}
     * @return {@code issuerId}, {@code keyId}, {@code firstSeenAt}, {@code lastSeenAt}, {@code last24h} and
     *         {@code last30d} ({@code verifications}, {@code failedProofs}), {@code windowCapped},
     *         {@code mandateRefusals} and {@code sessionsEnded} (counts by reason per window),
     *         {@code invalidConfirmations}, {@code computedAt}
     */
    public Map<String, Object> getIssuerHistory(String issuerId, String keyId) {
        Map<String, String> params = RouteRequest.params("issuerId", AgentRequest.issuerId(issuerId));
        Map<String, Object> query = AgentRequest.issuerHistoryQuery(keyId);
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("getAgentIssuerHistory", params, query, null,
                null)));
    }

    /**
     * Your agent endpoint domains ({@code GET /api/v1/identity/agents/endpoint-domains}): the hosts of your MCP / API
     * servers. A verify signature whose {@code @authority} is one of them, or one of the origins of your identity
     * publishable keys, is accepted. Passkey origins are not affected.
     *
     * @return {@code items} ({@code id}, {@code domain}, {@code createdBy}, {@code createdAt}) and {@code maxItems}
     */
    public Map<String, Object> listEndpointDomains() {
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("listAgentEndpointDomains", Map.of(), null,
                null, null)));
    }

    /**
     * Adds an agent endpoint domain ({@code POST /api/v1/identity/agents/endpoint-domains}). A domain the server would
     * refuse fails with a {@link com.lunixi.sdk.exception.ConfigurationException} before sending. Adding a registered
     * domain again changes nothing ({@code added: false}). At most
     * {@link IdentityAgentValues#ENDPOINT_DOMAIN_MAX} per account; one more throws with status 409 and code
     * {@link IdentityAgentValues.ErrorCode#ENDPOINT_DOMAIN_LIMIT_REACHED}.
     *
     * @param domain a host with an optional port ({@code mcp.shop.example}, {@code api.shop.example:8443}): no scheme,
     *               path, wildcard or IP address; sent as given (the server stores it lower-cased)
     * @return {@code added} and {@code domain}
     */
    public Map<String, Object> addEndpointDomain(String domain) {
        Map<String, Object> body = AgentRequest.endpointDomainBody(domain);
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("addAgentEndpointDomain", Map.of(), null, body,
                null)));
    }

    /**
     * Removes an agent endpoint domain ({@code DELETE /api/v1/identity/agents/endpoint-domains/{domainId}}); it takes
     * effect for the next verification. Not found throws with status 404 and code
     * {@link IdentityAgentValues.ErrorCode#ENDPOINT_DOMAIN_NOT_FOUND}.
     *
     * @param domainId the domain's {@code id} (a UUID)
     * @return {@code removed} and {@code domain}
     */
    public Map<String, Object> removeEndpointDomain(String domainId) {
        Map<String, String> params = RouteRequest.params("domainId", AgentRequest.uuid(domainId, "domainId"));
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("removeAgentEndpointDomain", params, null,
                null, null)));
    }

    /**
     * The shared agent publisher directory curated by Lunixi
     * ({@code GET /api/v1/identity/agents/publisher-directory}). A suspended entry makes the publisher inactive for
     * every account that enabled it.
     *
     * @return {@code items} ({@code directoryId}, {@code displayName}, {@code issuerId}, {@code signatureAgent},
     *         {@code keyDirectoryUrl}, {@code status}, {@code enabled}, {@code issuerStatus}, {@code updatedAt})
     */
    public Map<String, Object> listPublisherDirectory() {
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("listAgentPublisherDirectory", Map.of(), null,
                null, null)));
    }

    /**
     * Registers a directory publisher for your account without manual setup
     * ({@code POST /api/v1/identity/agents/publisher-directory/{directoryId}/enable}); idempotent ({@code changed:
     * false} when already enabled). Unknown: 404 {@link IdentityAgentValues.ErrorCode#PUBLISHER_DIRECTORY_NOT_FOUND};
     * suspended: 409 {@link IdentityAgentValues.ErrorCode#PUBLISHER_DIRECTORY_ENTRY_SUSPENDED}; registered by hand:
     * 409 {@link IdentityAgentValues.ErrorCode#PUBLISHER_DIRECTORY_ISSUER_CONFLICT}.
     *
     * @param directoryId the entry's {@code directoryId}
     * @return {@code changed} and {@code entry}
     */
    public Map<String, Object> enablePublisherDirectoryEntry(String directoryId) {
        Map<String, String> params = RouteRequest.params("directoryId", AgentRequest.directoryId(directoryId));
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("enableAgentPublisherDirectoryEntry", params,
                null, null, null)));
    }

    /**
     * Makes a directory publisher inactive for your account
     * ({@code DELETE /api/v1/identity/agents/publisher-directory/{directoryId}}). An entry that is not enabled for
     * your account throws with status 404 and code
     * {@link IdentityAgentValues.ErrorCode#PUBLISHER_DIRECTORY_NOT_ENABLED}.
     *
     * @param directoryId the entry's {@code directoryId}
     * @return {@code changed} and {@code directoryId}
     */
    public Map<String, Object> disablePublisherDirectoryEntry(String directoryId) {
        Map<String, String> params = RouteRequest.params("directoryId", AgentRequest.directoryId(directoryId));
        return RouteRequest.data(AgentRequest.rejectFailure(routes.send("disableAgentPublisherDirectoryEntry", params,
                null, null, null)));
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
