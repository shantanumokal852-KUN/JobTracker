package com.jobtracker.dto.dashboard;

import com.jobtracker.entity.enums.ActivityActionType;

import java.time.Instant;

public record ActivityLogResponse(
        Long id,
        ActivityActionType actionType,
        String entityType,
        Long entityId,
        String description,
        Instant createdAt
) {
}
