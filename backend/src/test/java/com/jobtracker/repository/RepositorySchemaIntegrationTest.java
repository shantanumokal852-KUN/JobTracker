package com.jobtracker.repository;

import com.jobtracker.entity.ActivityLog;
import com.jobtracker.entity.FollowUp;
import com.jobtracker.entity.Goal;
import com.jobtracker.entity.Interview;
import com.jobtracker.entity.JobApplication;
import com.jobtracker.entity.RefreshToken;
import com.jobtracker.entity.User;
import com.jobtracker.entity.enums.ActivityActionType;
import com.jobtracker.entity.enums.ApplicationStatus;
import com.jobtracker.entity.enums.GoalPeriodType;
import com.jobtracker.entity.enums.InterviewOutcome;
import com.jobtracker.entity.enums.InterviewType;
import com.jobtracker.entity.enums.JobType;
import com.jobtracker.entity.enums.Role;
import com.jobtracker.entity.enums.WorkMode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class RepositorySchemaIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private JobApplicationRepository applicationRepository;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private GoalRepository goalRepository;

    @Autowired
    private FollowUpRepository followUpRepository;

    @Autowired
    private ActivityLogRepository activityLogRepository;

    @Test
    void shouldPersistAndQueryAllEntitiesWithRelationships() {
        User user = new User();
        user.setFullName("Jane Doe");
        user.setEmail("jane.doe@example.com");
        user.setPasswordHash("$2a$10$dummyhashedpasswordvalue1234567890");
        user.setRole(Role.USER);
        user = userRepository.save(user);

        assertThat(user.getId()).isNotNull();
        assertThat(user.getCreatedAt()).isNotNull();
        assertThat(user.getUpdatedAt()).isNotNull();

        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setToken("sample-refresh-token-123");
        token.setExpiresAt(Instant.now().plus(7, ChronoUnit.DAYS));
        token = refreshTokenRepository.save(token);
        assertThat(refreshTokenRepository.findByToken("sample-refresh-token-123")).isPresent();

        JobApplication app = new JobApplication();
        app.setUser(user);
        app.setCompanyName("Acme Corp");
        app.setJobTitle("Backend Engineer Intern");
        app.setLocation("Remote");
        app.setJobType(JobType.INTERNSHIP);
        app.setWorkMode(WorkMode.REMOTE);
        app.setApplicationDate(LocalDate.now());
        app.setStatus(ApplicationStatus.INTERVIEW);
        app.setSource("LinkedIn");
        app = applicationRepository.save(app);

        Interview interview = new Interview();
        interview.setApplication(app);
        interview.setInterviewDate(Instant.now().plus(2, ChronoUnit.DAYS));
        interview.setInterviewType(InterviewType.TECHNICAL);
        interview.setInterviewRound(1);
        interview.setOutcome(InterviewOutcome.PENDING);
        interview = interviewRepository.save(interview);

        assertThat(interviewRepository.findByApplicationIdAndUserId(app.getId(), user.getId())).hasSize(1);
        assertThat(interviewRepository.findUpcomingByUserId(user.getId(), Instant.now(), InterviewOutcome.PENDING)).hasSize(1);

        Goal goal = new Goal();
        goal.setUser(user);
        goal.setPeriodType(GoalPeriodType.WEEKLY);
        goal.setTargetCount(10);
        goal.setStartDate(LocalDate.now().minusDays(2));
        goal.setEndDate(LocalDate.now().plusDays(4));
        goal.setTitle("Weekly Target");
        goal = goalRepository.save(goal);
        assertThat(goalRepository.findByUserIdOrderByStartDateDesc(user.getId())).hasSize(1);

        FollowUp followUp = new FollowUp();
        followUp.setUser(user);
        followUp.setApplication(app);
        followUp.setFollowUpDate(LocalDate.now().minusDays(1));
        followUp.setNotes("Send thank-you email");
        followUp = followUpRepository.save(followUp);
        assertThat(followUpRepository.findOverdueByUserId(user.getId(), LocalDate.now())).hasSize(1);

        ActivityLog log = new ActivityLog();
        log.setUser(user);
        log.setApplication(app);
        log.setActionType(ActivityActionType.INTERVIEW_SCHEDULED);
        log.setEntityType("INTERVIEW");
        log.setEntityId(interview.getId());
        log.setDescription("Scheduled technical interview at Acme Corp");
        activityLogRepository.save(log);
        assertThat(activityLogRepository.findByUserIdOrderByCreatedAtDesc(user.getId(), PageRequest.of(0, 10))).hasSize(1);
    }
}
