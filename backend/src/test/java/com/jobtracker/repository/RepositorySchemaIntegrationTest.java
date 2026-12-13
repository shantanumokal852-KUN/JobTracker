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
import com.jobtracker.util.TokenHashUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;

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

        Instant now = Instant.now();
        RefreshToken activeToken = new RefreshToken();
        activeToken.setUser(user);
        activeToken.setToken(TokenHashUtil.sha256Hex("sample-refresh-token-123"));
        activeToken.setExpiresAt(now.plus(7, ChronoUnit.DAYS));
        refreshTokenRepository.save(activeToken);
        assertThat(refreshTokenRepository.findByToken(TokenHashUtil.sha256Hex("sample-refresh-token-123"))).isPresent();

        RefreshToken recentRevoked = new RefreshToken();
        recentRevoked.setUser(user);
        recentRevoked.setToken(TokenHashUtil.sha256Hex("recent-revoked-token"));
        recentRevoked.setExpiresAt(now.plus(6, ChronoUnit.DAYS));
        recentRevoked.setRevoked(true);
        recentRevoked.setCreatedAt(now.minus(1, ChronoUnit.HOURS));
        refreshTokenRepository.save(recentRevoked);

        RefreshToken staleRevoked = new RefreshToken();
        staleRevoked.setUser(user);
        staleRevoked.setToken(TokenHashUtil.sha256Hex("stale-revoked-token"));
        staleRevoked.setExpiresAt(now.plus(6, ChronoUnit.DAYS));
        staleRevoked.setRevoked(true);
        staleRevoked.setCreatedAt(now.minus(8, ChronoUnit.DAYS));
        refreshTokenRepository.save(staleRevoked);

        RefreshToken expiredToken = new RefreshToken();
        expiredToken.setUser(user);
        expiredToken.setToken(TokenHashUtil.sha256Hex("expired-refresh-token"));
        expiredToken.setExpiresAt(now.minus(1, ChronoUnit.DAYS));
        refreshTokenRepository.save(expiredToken);

        int deleted = refreshTokenRepository.deleteExpiredOrStaleRevokedTokens(now, now.minus(7, ChronoUnit.DAYS));
        assertThat(deleted).isEqualTo(2);
        assertThat(refreshTokenRepository.findByToken(TokenHashUtil.sha256Hex("sample-refresh-token-123"))).isPresent();
        assertThat(refreshTokenRepository.findByToken(TokenHashUtil.sha256Hex("recent-revoked-token"))).isPresent();
        assertThat(refreshTokenRepository.findByToken(TokenHashUtil.sha256Hex("stale-revoked-token"))).isEmpty();
        assertThat(refreshTokenRepository.findByToken(TokenHashUtil.sha256Hex("expired-refresh-token"))).isEmpty();

        LocalDate utcToday = LocalDate.now(ZoneOffset.UTC);

        JobApplication app = new JobApplication();
        app.setUser(user);
        app.setCompanyName("Acme Corp");
        app.setJobTitle("Backend Engineer Intern");
        app.setLocation("Remote");
        app.setJobType(JobType.INTERNSHIP);
        app.setWorkMode(WorkMode.REMOTE);
        app.setApplicationDate(utcToday);
        app.setStatus(ApplicationStatus.INTERVIEW);
        app.setSource("LinkedIn");
        app = applicationRepository.save(app);

        User otherUser = new User();
        otherUser.setFullName("Other User");
        otherUser.setEmail("other@example.com");
        otherUser.setPasswordHash("$2a$10$dummyhashedpasswordvalue1234567890");
        otherUser.setRole(Role.USER);
        otherUser = userRepository.save(otherUser);

        JobApplication otherApp = new JobApplication();
        otherApp.setUser(otherUser);
        otherApp.setCompanyName("Other Corp");
        otherApp.setJobTitle("Other Role");
        otherApp.setApplicationDate(utcToday);
        otherApp.setStatus(ApplicationStatus.OFFER);
        applicationRepository.save(otherApp);

        Interview interview = new Interview();
        interview.setApplication(app);
        interview.setInterviewDate(Instant.now().plus(2, ChronoUnit.DAYS));
        interview.setInterviewType(InterviewType.TECHNICAL);
        interview.setInterviewRound(1);
        interview.setOutcome(InterviewOutcome.PENDING);
        interview = interviewRepository.save(interview);

        assertThat(interviewRepository.findByApplicationIdAndUserId(app.getId(), user.getId())).hasSize(1);
        assertThat(interviewRepository.findUpcomingByUserId(user.getId(), Instant.now(), InterviewOutcome.PENDING, PageRequest.of(0, 5))).hasSize(1);
        assertThat(interviewRepository.findDateAndOutcomeSince(user.getId(), Instant.now().minus(1, ChronoUnit.DAYS))).hasSize(1);

        Page<JobApplication> page = applicationRepository.findUserApplications(
                user.getId(),
                ApplicationStatus.INTERVIEW,
                PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "applicationDate"))
        );
        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(applicationRepository.countByStatusForUserAndDateRange(user.getId(), utcToday, utcToday)).hasSize(1);
        assertThat(applicationRepository.countMonthlyForUserAndDateRange(user.getId(), utcToday, utcToday)).hasSize(1);
        assertThat(applicationRepository.countInterviewedApplicationsForUserAndDateRange(
                user.getId(), utcToday, utcToday, List.of(ApplicationStatus.INTERVIEW, ApplicationStatus.OFFER))).isEqualTo(1L);
        assertThat(applicationRepository.countDailyByUserIdAndDateBetween(user.getId(), utcToday, utcToday)).hasSize(1);

        Goal goal = new Goal();
        goal.setUser(user);
        goal.setPeriodType(GoalPeriodType.WEEKLY);
        goal.setTargetCount(10);
        goal.setStartDate(utcToday.minusDays(2));
        goal.setEndDate(utcToday.plusDays(4));
        goal.setTitle("Weekly Target");
        goal = goalRepository.save(goal);
        assertThat(goalRepository.findByUserIdOrderByStartDateDesc(user.getId())).hasSize(1);

        FollowUp overdueFu = new FollowUp();
        overdueFu.setUser(user);
        overdueFu.setApplication(app);
        overdueFu.setFollowUpDate(utcToday.minusDays(1));
        overdueFu.setNotes("Send thank-you email");
        followUpRepository.save(overdueFu);

        FollowUp dueTodayFu = new FollowUp();
        dueTodayFu.setUser(user);
        dueTodayFu.setApplication(app);
        dueTodayFu.setFollowUpDate(utcToday);
        dueTodayFu.setNotes("Check in today");
        followUpRepository.save(dueTodayFu);

        FollowUp completedFu = new FollowUp();
        completedFu.setUser(user);
        completedFu.setApplication(app);
        completedFu.setFollowUpDate(utcToday.minusDays(3));
        completedFu.setCompleted(true);
        completedFu.setCompletedAt(Instant.now());
        followUpRepository.save(completedFu);

        assertThat(followUpRepository.findOverdueByUserId(user.getId(), utcToday)).hasSize(1);
        assertThat(followUpRepository.findUpcomingByUserId(user.getId(), utcToday)).hasSize(1);
        assertThat(followUpRepository.findCompletedByUserId(user.getId())).hasSize(1);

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
