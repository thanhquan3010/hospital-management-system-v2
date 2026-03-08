package com.hms.shared.api;

import java.time.Instant;
import java.util.List;

public record CollectionResponse<T>(
        List<T> items,
        Instant refreshedAt
) {
}

