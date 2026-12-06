package com.jobtracker.mapper;

import com.jobtracker.dto.goal.GoalResponse;
import com.jobtracker.entity.Goal;
import org.springframework.stereotype.Component;

@Component
public class GoalMapper {

    public GoalResponse toResponse(Goal entity, long completedCount) {
        int target = entity.getTargetCount() != null ? entity.getTargetCount() : 0;
        double progress = target > 0
                ? Math.min(100.0, Math.round((completedCount * 1000.0) / target) / 10.0)
                : 0.0;
        boolean achieved = target > 0 && completedCount >= target;

        return new GoalResponse(
                entity.getId(),
                entity.getPeriodType(),
                entity.getTargetCount(),
                completedCount,
                progress,
                achieved,
                entity.getStartDate(),
                entity.getEndDate(),
                entity.getTitle(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    public String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
