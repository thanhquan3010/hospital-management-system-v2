package com.hms.safety.api;

import java.util.UUID;

import jakarta.validation.Valid;

import com.hms.safety.api.SafetyApiModels.CreateOverrideRequest;
import com.hms.safety.api.SafetyApiModels.OverrideDecisionRequest;
import com.hms.safety.api.SafetyApiModels.OverrideRequestResponse;
import com.hms.safety.application.OverrideRequestService;
import com.hms.shared.infrastructure.config.CorrelationIdFilter;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/safety/override-requests")
public class SafetyController {
    private final OverrideRequestService overrideRequestService;

    public SafetyController(OverrideRequestService overrideRequestService) {
        this.overrideRequestService = overrideRequestService;
    }

    @PostMapping
    public OverrideRequestResponse createOverrideRequest(
            @Valid @RequestBody CreateOverrideRequest request,
            @RequestHeader(CorrelationIdFilter.HEADER_NAME) String correlationId
    ) {
        return overrideRequestService.create(request, correlationId);
    }

    @PostMapping("/{requestId}/approve")
    public OverrideRequestResponse approveOverrideRequest(
            @PathVariable UUID requestId,
            @Valid @RequestBody OverrideDecisionRequest request,
            @RequestHeader(CorrelationIdFilter.HEADER_NAME) String correlationId
    ) {
        return overrideRequestService.approve(requestId, request, correlationId);
    }

    @PostMapping("/{requestId}/deny")
    public OverrideRequestResponse denyOverrideRequest(
            @PathVariable UUID requestId,
            @Valid @RequestBody OverrideDecisionRequest request,
            @RequestHeader(CorrelationIdFilter.HEADER_NAME) String correlationId
    ) {
        return overrideRequestService.deny(requestId, request, correlationId);
    }
}
