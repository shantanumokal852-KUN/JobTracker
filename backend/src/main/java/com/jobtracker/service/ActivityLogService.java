package com.jobtracker.service;

import com.jobtracker.entity.ActivityLog;
import com.jobtracker.entity.JobApplication;
import com.jobtracker.entity.User;
import com.jobtracker.entity.enums.ActivityActionType;
import com.jobtracker.repository.ActivityLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ActivityLogService {

    private final ActivityLogRepository activityLogRepository;

    public ActivityLogService(ActivityLogRepository activityLogRepository) {
        this.activityLogRepository = activityLogRepository;
    }

    @Transactional
    public void record(
            User user,
            JobApplication application,
            ActivityActionType actionType,
            String entityType,
            Long entityId,
            String description
    ) {
        ActivityLog entry = new ActivityLog();
        entry.setUser(user);
        entry.setApplication(application);
        entry.setActionType(actionType);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setDescription(description);
        activityLogRepository.save(entry);
    }
}
