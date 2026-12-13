package com.jobtracker.service;

import com.jobtracker.dto.analytics.AnalyticsResponse;
import com.jobtracker.entity.enums.ApplicationStatus;
import com.jobtracker.exception.BadRequestException;
import com.jobtracker.repository.JobApplicationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceUnitTest {

    @Mock
    private JobApplicationRepository applicationRepository;

    private AnalyticsService service;

    @BeforeEach
    void setUp() {
        service = new AnalyticsService(applicationRepository);
    }

    @Test
    void getAnalyticsShouldHandleEmptyDatasetSafelyWithoutExtraQueries() {
        when(applicationRepository.countByStatusForUserAndDateRange(eq(1L), isNull(), isNull()))
                .thenReturn(List.of());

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

        verify(applicationRepository, never()).countByCompanyForUserAndDateRange(any(), any(), any());
        verify(applicationRepository, never()).countBySourceForUserAndDateRange(any(), any(), any());
    }

    @Test
    void getAnalyticsShouldComputeRatesTrendsCompaniesAndSourcesAccurately() {
        when(applicationRepository.countByStatusForUserAndDateRange(eq(1L), isNull(), isNull()))
                .thenReturn(List.<Object[]>of(
                        new Object[]{ApplicationStatus.OFFER, 1L},
                        new Object[]{ApplicationStatus.REJECTED, 1L},
                        new Object[]{ApplicationStatus.INTERVIEW, 1L},
                        new Object[]{ApplicationStatus.APPLIED, 1L}
                ));
        when(applicationRepository.countInterviewedApplicationsForUserAndDateRange(
                eq(1L), isNull(), isNull(), any()))
                .thenReturn(3L);
        when(applicationRepository.countMonthlyForUserAndDateRange(eq(1L), isNull(), isNull()))
                .thenReturn(List.<Object[]>of(
                        new Object[]{2026, 10, 2L},
                        new Object[]{2026, 11, 2L}
                ));
        when(applicationRepository.countByCompanyForUserAndDateRange(eq(1L), isNull(), isNull()))
                .thenReturn(List.<Object[]>of(
                        new Object[]{"Acme Corp", 1L},
                        new Object[]{"acme corp", 1L},
                        new Object[]{"Beta Labs", 1L},
                        new Object[]{"Gamma Tech", 1L}
                ));
        when(applicationRepository.countBySourceForUserAndDateRange(eq(1L), isNull(), isNull()))
                .thenReturn(List.<Object[]>of(
                        new Object[]{"LinkedIn", 2L},
                        new Object[]{"Referral", 1L},
                        new Object[]{null, 1L}
                ));

        AnalyticsResponse response = service.getAnalytics(1L, null, null);

        assertThat(response.totalApplications()).isEqualTo(4);
        assertThat(response.interviewedApplications()).isEqualTo(3);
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
    void getAnalyticsShouldForwardOpenEndedDateFiltersAndFillContinuousMonths() {
        LocalDate febStart = LocalDate.of(2026, 2, 1);
        when(applicationRepository.countByStatusForUserAndDateRange(eq(1L), eq(febStart), isNull()))
                .thenReturn(List.<Object[]>of(new Object[]{ApplicationStatus.OFFER, 1L}));
        when(applicationRepository.countInterviewedApplicationsForUserAndDateRange(
                eq(1L), eq(febStart), isNull(), any()))
                .thenReturn(1L);
        when(applicationRepository.countMonthlyForUserAndDateRange(eq(1L), eq(febStart), isNull()))
                .thenReturn(List.<Object[]>of(new Object[]{2026, 3, 1L}));
        when(applicationRepository.countByCompanyForUserAndDateRange(eq(1L), eq(febStart), isNull()))
                .thenReturn(List.<Object[]>of(new Object[]{"Beta", 1L}));
        when(applicationRepository.countBySourceForUserAndDateRange(eq(1L), eq(febStart), isNull()))
                .thenReturn(List.<Object[]>of(new Object[]{"Referral", 1L}));

        AnalyticsResponse fromFeb = service.getAnalytics(1L, febStart, null);
        assertThat(fromFeb.totalApplications()).isEqualTo(1);
        assertThat(fromFeb.offerApplications()).isEqualTo(1);
        assertThat(fromFeb.offerConversionRate()).isEqualTo(100.0);

        LocalDate q1Start = LocalDate.of(2026, 1, 1);
        LocalDate q1End = LocalDate.of(2026, 3, 31);
        when(applicationRepository.countByStatusForUserAndDateRange(1L, q1Start, q1End))
                .thenReturn(List.<Object[]>of(
                        new Object[]{ApplicationStatus.APPLIED, 1L},
                        new Object[]{ApplicationStatus.OFFER, 1L}
                ));
        when(applicationRepository.countInterviewedApplicationsForUserAndDateRange(
                eq(1L), eq(q1Start), eq(q1End), any()))
                .thenReturn(1L);
        when(applicationRepository.countMonthlyForUserAndDateRange(1L, q1Start, q1End))
                .thenReturn(List.<Object[]>of(
                        new Object[]{2026, 1, 1L},
                        new Object[]{2026, 3, 1L}
                ));
        when(applicationRepository.countByCompanyForUserAndDateRange(1L, q1Start, q1End))
                .thenReturn(List.<Object[]>of(
                        new Object[]{"Alpha", 1L},
                        new Object[]{"Beta", 1L}
                ));
        when(applicationRepository.countBySourceForUserAndDateRange(1L, q1Start, q1End))
                .thenReturn(List.<Object[]>of(
                        new Object[]{"LinkedIn", 1L},
                        new Object[]{"Referral", 1L}
                ));

        AnalyticsResponse q1 = service.getAnalytics(1L, q1Start, q1End);
        assertThat(q1.monthlyTrends()).hasSize(3);
        assertThat(q1.monthlyTrends().get(0).month()).isEqualTo("2026-01");
        assertThat(q1.monthlyTrends().get(1).month()).isEqualTo("2026-02");
        assertThat(q1.monthlyTrends().get(1).count()).isZero();
        assertThat(q1.monthlyTrends().get(2).month()).isEqualTo("2026-03");
    }
}
