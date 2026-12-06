package com.jobtracker.service;

import com.jobtracker.dto.interview.InterviewOutcomeUpdateRequest;
import com.jobtracker.dto.interview.InterviewRequest;
import com.jobtracker.dto.interview.InterviewResponse;
import com.jobtracker.entity.Interview;
import com.jobtracker.entity.JobApplication;
import com.jobtracker.entity.User;
import com.jobtracker.entity.enums.ActivityActionType;
import com.jobtracker.entity.enums.InterviewOutcome;
import com.jobtracker.entity.enums.InterviewType;
import com.jobtracker.exception.BadRequestException;
import com.jobtracker.exception.ResourceNotFoundException;
import com.jobtracker.mapper.InterviewMapper;
import com.jobtracker.repository.InterviewRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InterviewServiceUnitTest {

    @Mock
    private InterviewRepository interviewRepository;
    @Mock
    private JobApplicationService jobApplicationService;
    @Mock
    private ActivityLogService activityLogService;

    private InterviewService service;

    @BeforeEach
    void setUp() {
        service = new InterviewService(
                interviewRepository,
                jobApplicationService,
                activityLogService,
                new InterviewMapper()
        );
    }

    @Test
    void createInterviewShouldSaveAndRecordActivityLog() {
        User user = buildUser(1L);
        JobApplication app = buildApplication(10L, user);
        Instant futureDate = Instant.now().plus(2, ChronoUnit.DAYS);

        InterviewRequest request = new InterviewRequest(
                10L,
                futureDate,
                InterviewType.TECHNICAL,
                1,
                "  Jane Doe ",
                " https://meet.example.com/abc ",
                " Prep system design ",
                null
        );

        when(jobApplicationService.findOwnedApplication(1L, 10L)).thenReturn(app);
        when(interviewRepository.save(any(Interview.class))).thenAnswer(inv -> {
            Interview saved = inv.getArgument(0);
            saved.setId(55L);
            return saved;
        });

        InterviewResponse response = service.createInterview(1L, request);

        assertThat(response.id()).isEqualTo(55L);
        assertThat(response.applicationId()).isEqualTo(10L);
        assertThat(response.companyName()).isEqualTo("Acme Corp");
        assertThat(response.outcome()).isEqualTo(InterviewOutcome.PENDING);
        assertThat(response.interviewerName()).isEqualTo("Jane Doe");

        verify(activityLogService).record(
                eq(user),
                eq(app),
                eq(ActivityActionType.INTERVIEW_SCHEDULED),
                eq("INTERVIEW"),
                eq(55L),
                eq("Scheduled Round 1 TECHNICAL interview for Backend Engineer at Acme Corp")
        );
    }

    @Test
    void listInterviewsShouldRejectInvalidFilter() {
        assertThatThrownBy(() -> service.listInterviews(1L, "invalid", null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Invalid filter");
    }

    @Test
    void listInterviewsByApplicationShouldVerifyOwnership() {
        User user = buildUser(1L);
        JobApplication app = buildApplication(10L, user);
        Interview interview = buildInterview(33L, app, InterviewOutcome.PENDING);

        when(jobApplicationService.findOwnedApplication(1L, 10L)).thenReturn(app);
        when(interviewRepository.findByApplicationIdAndUserId(10L, 1L)).thenReturn(List.of(interview));

        List<InterviewResponse> results = service.listInterviews(1L, "all", 10L);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).id()).isEqualTo(33L);
        verify(jobApplicationService).findOwnedApplication(1L, 10L);
    }

    @Test
    void updateOutcomeShouldRecordCompletedActivityAndPreserveNotesWhenNull() {
        User user = buildUser(1L);
        JobApplication app = buildApplication(10L, user);
        Interview existing = buildInterview(40L, app, InterviewOutcome.PENDING);
        existing.setNotes("Initial prep notes");

        when(interviewRepository.findByIdAndUserId(40L, 1L)).thenReturn(Optional.of(existing));
        when(interviewRepository.save(any(Interview.class))).thenAnswer(inv -> inv.getArgument(0));

        InterviewResponse updated = service.updateOutcome(
                1L,
                40L,
                new InterviewOutcomeUpdateRequest(InterviewOutcome.PASSED, null)
        );

        assertThat(updated.outcome()).isEqualTo(InterviewOutcome.PASSED);
        assertThat(updated.notes()).isEqualTo("Initial prep notes");
        verify(activityLogService).record(
                eq(user),
                eq(app),
                eq(ActivityActionType.INTERVIEW_COMPLETED),
                eq("INTERVIEW"),
                eq(40L),
                eq("Updated interview outcome to PASSED for Backend Engineer at Acme Corp")
        );
    }

    @Test
    void deleteInterviewShouldThrowWhenNotOwned() {
        when(interviewRepository.findByIdAndUserId(99L, 2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteInterview(2L, 99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Interview not found");
    }

    private User buildUser(Long id) {
        User user = new User();
        user.setId(id);
        return user;
    }

    private JobApplication buildApplication(Long id, User user) {
        JobApplication app = new JobApplication();
        app.setId(id);
        app.setUser(user);
        app.setCompanyName("Acme Corp");
        app.setJobTitle("Backend Engineer");
        return app;
    }

    private Interview buildInterview(Long id, JobApplication app, InterviewOutcome outcome) {
        Interview interview = new Interview();
        interview.setId(id);
        interview.setApplication(app);
        interview.setInterviewDate(Instant.now().plus(1, ChronoUnit.DAYS));
        interview.setInterviewType(InterviewType.TECHNICAL);
        interview.setInterviewRound(1);
        interview.setOutcome(outcome);
        return interview;
    }
}
