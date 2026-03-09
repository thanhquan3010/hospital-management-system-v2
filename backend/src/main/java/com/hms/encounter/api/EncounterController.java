package com.hms.encounter.api;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import com.hms.encounter.api.EncounterApiModels.ActivateOrdersRequest;
import com.hms.encounter.api.EncounterApiModels.AcceptHandoffRequest;
import com.hms.encounter.api.EncounterApiModels.CloseEncounterRequest;
import com.hms.encounter.api.EncounterApiModels.EncounterDetailResponse;
import com.hms.encounter.api.EncounterApiModels.EncounterWorklistItem;
import com.hms.encounter.api.EncounterApiModels.MarkReadyForDischargeRequest;
import com.hms.encounter.api.EncounterApiModels.OpenEncounterRequest;
import com.hms.encounter.api.EncounterApiModels.RequestHandoffRequest;
import com.hms.encounter.api.EncounterApiModels.TransitionRequest;
import com.hms.encounter.application.EncounterCommandService;
import com.hms.encounter.application.EncounterQueryService;
import com.hms.shared.api.ApiException;
import com.hms.shared.api.CollectionResponse;
import com.hms.shared.api.CommandResult;
import com.hms.shared.api.FieldViolation;
import com.hms.shared.api.StaffRole;
import com.hms.shared.application.IdempotencyService;
import com.hms.shared.infrastructure.config.CorrelationIdFilter;

import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/v1/encounters")
public class EncounterController {
    private final EncounterCommandService encounterCommandService;
    private final EncounterQueryService encounterQueryService;
    private final IdempotencyService idempotencyService;

    public EncounterController(
            EncounterCommandService encounterCommandService,
            EncounterQueryService encounterQueryService,
            IdempotencyService idempotencyService
    ) {
        this.encounterCommandService = encounterCommandService;
        this.encounterQueryService = encounterQueryService;
        this.idempotencyService = idempotencyService;
    }

    @PostMapping
    public CommandResult openEncounter(
            @Valid @RequestBody OpenEncounterRequest request,
            @RequestHeader(CorrelationIdFilter.HEADER_NAME) String correlationId,
            @RequestHeader("Idempotency-Key") String idempotencyKey
    ) {
        String endpointKey = "POST:/api/v1/encounters";
        return idempotencyService.find(endpointKey, idempotencyKey, CommandResult.class)
                .orElseGet(() -> {
                    CommandResult result = encounterCommandService.openEncounter(request, correlationId);
                    idempotencyService.store(endpointKey, idempotencyKey, result);
                    return result;
                });
    }

    @PostMapping("/{encounterId}/check-in")
    public CommandResult checkIn(
            @PathVariable UUID encounterId,
            @Valid @RequestBody TransitionRequest request,
            @RequestHeader(CorrelationIdFilter.HEADER_NAME) String correlationId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader("If-Match") String ifMatch
    ) {
        validateExpectedVersion(ifMatch, request.expectedVersion());
        return cacheableTransition("POST:/api/v1/encounters/" + encounterId + "/check-in", idempotencyKey,
                () -> encounterCommandService.checkIn(encounterId, request, correlationId));
    }

    @PostMapping("/{encounterId}/assessment/start")
    public CommandResult startAssessment(
            @PathVariable UUID encounterId,
            @Valid @RequestBody TransitionRequest request,
            @RequestHeader(CorrelationIdFilter.HEADER_NAME) String correlationId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader("If-Match") String ifMatch
    ) {
        validateExpectedVersion(ifMatch, request.expectedVersion());
        return cacheableTransition("POST:/api/v1/encounters/" + encounterId + "/assessment/start", idempotencyKey,
                () -> encounterCommandService.startAssessment(encounterId, request, correlationId));
    }

    @PostMapping("/{encounterId}/consultation/start")
    public CommandResult startConsultation(
            @PathVariable UUID encounterId,
            @Valid @RequestBody TransitionRequest request,
            @RequestHeader(CorrelationIdFilter.HEADER_NAME) String correlationId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader("If-Match") String ifMatch
    ) {
        validateExpectedVersion(ifMatch, request.expectedVersion());
        return cacheableTransition("POST:/api/v1/encounters/" + encounterId + "/consultation/start", idempotencyKey,
                () -> encounterCommandService.startConsultation(encounterId, request, correlationId));
    }

    @PostMapping("/{encounterId}/orders/activate")
    public CommandResult activateOrders(
            @PathVariable UUID encounterId,
            @Valid @RequestBody ActivateOrdersRequest request,
            @RequestHeader(CorrelationIdFilter.HEADER_NAME) String correlationId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader("If-Match") String ifMatch
    ) {
        validateExpectedVersion(ifMatch, request.expectedVersion());
        return cacheableTransition("POST:/api/v1/encounters/" + encounterId + "/orders/activate", idempotencyKey,
                () -> encounterCommandService.activateOrders(encounterId, request, correlationId));
    }

    @PostMapping("/{encounterId}/treatment/start")
    public CommandResult startTreatment(
            @PathVariable UUID encounterId,
            @Valid @RequestBody TransitionRequest request,
            @RequestHeader(CorrelationIdFilter.HEADER_NAME) String correlationId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader("If-Match") String ifMatch
    ) {
        validateExpectedVersion(ifMatch, request.expectedVersion());
        return cacheableTransition("POST:/api/v1/encounters/" + encounterId + "/treatment/start", idempotencyKey,
                () -> encounterCommandService.startTreatment(encounterId, request, correlationId));
    }

    @PostMapping("/{encounterId}/handoffs")
    public CommandResult requestHandoff(
            @PathVariable UUID encounterId,
            @Valid @RequestBody RequestHandoffRequest request,
            @RequestHeader(CorrelationIdFilter.HEADER_NAME) String correlationId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader("If-Match") String ifMatch
    ) {
        validateExpectedVersion(ifMatch, request.expectedVersion());
        validateRequestHandoffRequest(request);
        return cacheableTransition("POST:/api/v1/encounters/" + encounterId + "/handoffs", idempotencyKey,
                () -> encounterCommandService.requestHandoff(encounterId, request, correlationId));
    }

    @PostMapping("/{encounterId}/handoffs/{handoffId}/accept")
    public CommandResult acceptHandoff(
            @PathVariable UUID encounterId,
            @PathVariable UUID handoffId,
            @Valid @RequestBody AcceptHandoffRequest request,
            @RequestHeader(CorrelationIdFilter.HEADER_NAME) String correlationId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader("If-Match") String ifMatch
    ) {
        validateExpectedVersion(ifMatch, request.expectedVersion());
        validateAcceptHandoffRequest(request);
        return cacheableTransition("POST:/api/v1/encounters/" + encounterId + "/handoffs/" + handoffId + "/accept", idempotencyKey,
                () -> encounterCommandService.acceptHandoff(encounterId, handoffId, request, correlationId));
    }

    @PostMapping("/{encounterId}/discharge-ready")
    public CommandResult markReadyForDischarge(
            @PathVariable UUID encounterId,
            @Valid @RequestBody MarkReadyForDischargeRequest request,
            @RequestHeader(CorrelationIdFilter.HEADER_NAME) String correlationId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader("If-Match") String ifMatch
    ) {
        validateExpectedVersion(ifMatch, request.expectedVersion());
        return cacheableTransition("POST:/api/v1/encounters/" + encounterId + "/discharge-ready", idempotencyKey,
                () -> encounterCommandService.markReadyForDischarge(encounterId, request, correlationId));
    }

    @PostMapping("/{encounterId}/close")
    public CommandResult closeEncounter(
            @PathVariable UUID encounterId,
            @Valid @RequestBody CloseEncounterRequest request,
            @RequestHeader(CorrelationIdFilter.HEADER_NAME) String correlationId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader("If-Match") String ifMatch
    ) {
        validateExpectedVersion(ifMatch, request.expectedVersion());
        return cacheableTransition("POST:/api/v1/encounters/" + encounterId + "/close", idempotencyKey,
                () -> encounterCommandService.closeEncounter(encounterId, request, correlationId));
    }

    @GetMapping("/worklist")
    public CollectionResponse<EncounterWorklistItem> listWorklist(
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String departmentId,
            @RequestParam(required = false) String actorId,
            @RequestParam(required = false) StaffRole role
    ) {
        return encounterQueryService.listWorklist(state, departmentId, actorId, role);
    }

    @GetMapping("/{encounterId}")
    public EncounterDetailResponse getEncounterDetail(@PathVariable UUID encounterId) {
        return encounterQueryService.getEncounterDetail(encounterId);
    }

    private CommandResult cacheableTransition(String endpointKey, String idempotencyKey, CommandSupplier supplier) {
        return idempotencyService.find(endpointKey, idempotencyKey, CommandResult.class)
                .orElseGet(() -> {
                    CommandResult result = supplier.get();
                    idempotencyService.store(endpointKey, idempotencyKey, result);
                    return result;
                });
    }

    private void validateExpectedVersion(String ifMatch, Long expectedVersion) {
        long headerVersion;
        try {
            headerVersion = Long.parseLong(ifMatch.replace("\"", ""));
        } catch (NumberFormatException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_IF_MATCH", "If-Match must be a numeric version.");
        }
        if (headerVersion != expectedVersion) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VERSION_HEADER_MISMATCH", "If-Match must equal expectedVersion.");
        }
    }

    private void validateRequestHandoffRequest(RequestHandoffRequest request) {
        List<FieldViolation> violations = new ArrayList<>();
        boolean hasTargetUserId = hasText(request.targetUserId());

        validateOptionalText(request.targetUserId(), "targetUserId", violations);
        validateOptionalText(request.targetDepartmentId(), "targetDepartmentId", violations);
        validateOptionalTextList(request.openOrderIds(), "openOrderIds", violations);
        validateOptionalTextList(request.pendingTaskIds(), "pendingTaskIds", violations);
        validateOptionalTextList(request.blockers(), "blockers", violations);

        if (hasTargetUserId && request.targetDepartmentId() != null) {
            violations.add(new FieldViolation(
                    "targetDepartmentId",
                    "targetDepartmentId must be omitted when targetUserId is provided."
            ));
        }

        throwValidationFailed(violations);
    }

    private void validateAcceptHandoffRequest(AcceptHandoffRequest request) {
        List<FieldViolation> violations = new ArrayList<>();
        validateOptionalText(request.comment(), "comment", violations);
        throwValidationFailed(violations);
    }

    private void validateOptionalText(String value, String fieldName, List<FieldViolation> violations) {
        if (value != null && !hasText(value)) {
            violations.add(new FieldViolation(fieldName, fieldName + " must not be blank."));
        }
    }

    private void validateOptionalTextList(List<String> values, String fieldName, List<FieldViolation> violations) {
        if (values == null) {
            return;
        }
        for (int index = 0; index < values.size(); index++) {
            if (!hasText(values.get(index))) {
                violations.add(new FieldViolation(
                        fieldName + "[" + index + "]",
                        fieldName + "[" + index + "] must not be blank."
                ));
            }
        }
    }

    private void throwValidationFailed(List<FieldViolation> violations) {
        if (!violations.isEmpty()) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "VALIDATION_FAILED",
                    "Request body is invalid.",
                    violations,
                    null
            );
        }
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    @FunctionalInterface
    private interface CommandSupplier {
        CommandResult get();
    }
}
