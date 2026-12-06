package com.jobtracker.service;

import com.jobtracker.dto.analytics.AnalyticsResponse;
import com.jobtracker.entity.Interview;
import com.jobtracker.entity.JobApplication;
import com.jobtracker.entity.User;
import com.jobtracker.entity.enums.ApplicationStatus;
import com.jobtracker.entity.enums.InterviewOutcome;
import com.jobtracker.entity.enums.InterviewType;
import com.jobtracker.exception.BadRequestException;
import com.jobtracker.repository.InterviewRepository;
import com.jobtracker.repository.JobApplicationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceUnitTest {

    @Mock
    private JobApplicationRepository applicationRepository;
    @Mock
    private InterviewRepository interviewRepository;

    private AnalyticsService service;

    @BeforeEach
    void setUp() {
        service = new AnalyticsService(applicationRepository, interviewRepository);
    }

    @Test
    void getAnalyticsShouldHandleEmptyDatasetSafely() {
        when(applicationRepository.findByUserId(1L)).thenReturn(List.of());
        when(interviewRepository.findAllByUserId(1L)).thenReturn(List.of());

        AnalyticsResponse response = service.getAnalytics(1L, null, null);

        assertThat(response.totalApplications()).isZero();
        assertThat(response.interviewedApplications()).isZero();
        assertThat(response.offerApplications()).isZero();
        assertThat(response.rejectedApplications()).isZero();
        assertThat(response.interviewConversionRate()).isZero();
        assertThat(response.offerConversionRate()).isZero();
        assertThat(response.rejectionRate()).isZero();
        assertThat(response.monthlyTrends()).isEmpty();
        assertThat(response.companyDistribution()).isEmpty();
        assertThat(response.sourceAnalysis()).isEmpty();
        assertThat(response.statusDistribution()).hasSize(ApplicationStatus.values().length);
    }

    @Test
    void getAnalyticsShouldComputeRatesTrendsCompaniesAndSourcesAccurately() {
        User user = new User();
        user.setId(1L);

        JobApplication a1 = app(10L, user, "Acme Corp", LocalDate.of(2026, 10, 5), ApplicationStatus.OFFER, "LinkedIn");
        JobApplication a2 = app(11L, user, "acme corp", LocalDate.of(2026, 10, 12), ApplicationStatus.REJECTED, "Referral");
        JobApplication a3 = app(12L, user, "Beta Labs", LocalDate.of(2026, 11, 2), ApplicationStatus.INTERVIEW, "LinkedIn");
        JobApplication a4 = app(13L, user, "Gamma Tech", LocalDate.of(2026, 11, 15), ApplicationStatus.APPLIED, null);

        // a2 was rejected after having an interview recorded
        Interview interviewForA2 = new Interview();
        interviewForA2.setId(99L);
        interviewForA2.setApplication(a2);
        interviewForA2.setInterviewDate(Instant.now());
        interviewForA2.setInterviewType(InterviewType.TECHNICAL);
        interviewForA2.setInterviewRound(1);
        interviewForA2.setOutcome(InterviewOutcome.FAILED);

        when(applicationRepository.findByUserId(1L)).thenReturn(List.of(a1, a2, a3, a4));
        when(interviewRepository.findAllByUserId(1L)).thenReturn(List.of(interviewForA2));

        AnalyticsResponse response = service.getAnalytics(1L, null, null);

        assertThat(response.totalApplications()).isEqualTo(4);
        assertThat(response.interviewedApplications()).isEqualTo(3); // a1 (OFFER), a2 (has interview), a3 (INTERVIEW)
        assertThat(response.offerApplications()).isEqualTo(1);
        assertThat(response.rejectedApplications()).isEqualTo(1);
        assertThat(response.interviewConversionRate()).isEqualTo(75.0);
        assertThat(response.offerConversionRate()).isEqualTo(25.0);
        assertThat(response.rejectionRate()).isEqualTo(25.0);

        assertThat(response.monthlyTrends()).hasSize(2);
        assertThat(response.monthlyTrends().get(0).month()).isEqualTo("2026-10");
        assertThat(response.monthlyTrends().get(0).count()).isEqualTo(2);
        assertThat(response.monthlyTrends().get(1).month()).isEqualTo("2026-11");
        assertThat(response.monthlyTrends().get(1).count()).isEqualTo(2);

        assertThat(response.companyDistribution()).hasSize(3);
        assertThat(response.companyDistribution().get(0).name()).isEqualTo("Acme Corp");
        assertThat(response.companyDistribution().get(0).count()).isEqualTo(2);
        assertThat(response.companyDistribution().get(0).percentage()).isEqualTo(50.0);

        assertThat(response.sourceAnalysis()).hasSize(3);
        assertThat(response.sourceAnalysis().get(0).name()).isEqualTo("LinkedIn");
        assertThat(response.sourceAnalysis().get(0).count()).isEqualTo(2);
        assertThat(response.sourceAnalysis().stream().anyMatch(s -> s.name().equals("Unspecified"))).isTrue();
    }

    @Test
    void getAnalyticsShouldRejectInvalidDateRange() {
        LocalDate start = LocalDate.of(2026, 12, 10);
        LocalDate end = LocalDate.of(2026, 12, 1);

        assertThatThrownBy(() -> service.getAnalytics(1L, start, end))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Start date must not be after end date");
    }

    @Test
    void getAnalyticsShouldSupportOpenEndedDateFiltersAndFillContinuousMonths() {
        User user = new User();
        user.setId(1L);

        JobApplication jan = app(1L, user, "Alpha", LocalDate.of(2026, 1, 10), ApplicationStatus.APPLIED, "LinkedIn");
        JobApplication mar = app(2L, user, "Beta", LocalDate.of(2026, 3, 15), ApplicationStatus.OFFER, "Referral");

        when(applicationRepository.findByUserId(1L)).thenReturn(List.of(jan, mar));
        when(interviewRepository.findAllByUserId(1L)).thenReturn(List.of());

        AnalyticsResponse fromFeb = service.getAnalytics(1L, LocalDate.of(2026, 2, 1), null);
        assertThat(fromFeb.totalApplications()).isEqualTo(1);
        assertThat(fromFeb.offerApplications()).isEqualTo(1);
        assertThat(fromFeb.offerConversionRate()).isEqualTo(100.0);

        when(applicationRepository.findByUserIdAndApplicationDateBetween(
                1L, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)))
                .thenReturn(List.of(jan, mar));

        AnalyticsResponse q1 = service.getAnalytics(1L, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31));
        assertThat(q1.monthlyTrends()).hasSize(3);
        assertThat(q1.monthlyTrends().get(0).month()).isEqualTo("2026-01");
        assertThat(q1.monthlyTrends().get(1).month()).isEqualTo("2026-02");
        assertThat(q1.monthlyTrends().get(1).count()).isZero();
        assertThat(q1.monthlyTrends().get(2).month()).isEqualTo("2026-03");
    }

    private JobApplication app(
            Long id,
            User user,
            String company,
            LocalDate date,
            ApplicationStatus status,
            String source
    ) {
        JobApplication app = new JobApplication();
        app.setId(id);
        app.setUser(user);
        app.setCompanyName(company);
        app.setJobTitle("Software Engineer");
        app.setApplicationDate(date);
        app.setStatus(status);
        app.setSource(source);
        return app;
    }
}
