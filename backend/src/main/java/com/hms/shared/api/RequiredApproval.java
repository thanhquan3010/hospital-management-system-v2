package com.hms.shared.api;

import java.util.List;

public record RequiredApproval(
        String approvalType,
        List<String> requiredRoles,
        String reason
) {
}

