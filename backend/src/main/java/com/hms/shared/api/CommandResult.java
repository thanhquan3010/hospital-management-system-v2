package com.hms.shared.api;

import java.util.List;

public record CommandResult(
        String commandId,
        String encounterId,
        String transitionType,
        String fromState,
        String toState,
        CommandOutcome outcome,
        List<String> gateIds,
        List<BlockingReason> blockingReasons,
        List<RequiredApproval> requiredApprovals,
        List<EventReference> emittedEvents,
        boolean reconciliationRequired,
        String auditReference,
        Long encounterVersion
) {
}

