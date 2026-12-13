package com.jobtracker.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobtracker.dto.application.ApplicationRequest;
import com.jobtracker.dto.auth.RegisterRequest;
import com.jobtracker.dto.interview.InterviewRequest;
import com.jobtracker.entity.enums.ApplicationStatus;
import com.jobtracker.entity.enums.InterviewOutcome;
import com.jobtracker.entity.enums.InterviewType;
import com.jobtracker.repository.ActivityLogRepository;
import com.jobtracker.repository.InterviewRepository;
import com.jobtracker.repository.JobApplicationRepository;
import com.jobtracker.repository.RefreshTokenRepository;
import com.jobtracker.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DashboardAnalyticsControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ActivityLogRepository activityLogRepository;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        activityLogRepository.deleteAll();
        interviewRepository.deleteAll();
        jobApplicationRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void shouldRejectUnauthenticatedDashboardAndAnalyticsRequests() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/analytics")).andExpect(status().isUnauthorized());
    }

    @Test
    void shouldReturnUserScopedDashboardAndFilteredAnalytics() throws Exception {
        String aliceToken = registerAndGetToken("Alice", "alice-dash@example.com");
        String bobToken = registerAndGetToken("Bob", "bob-dash@example.com");

        LocalDate today = LocalDate.now();
        LocalDate twoMonthsAgo = today.minusMonths(2);

        long app1 = createApp(aliceToken, "Stripe", "SWE Intern", twoMonthsAgo, ApplicationStatus.APPLIED, "LinkedIn");
        long app2 = createApp(aliceToken, "Datadog", "Java Engineer", today, ApplicationStatus.OFFER, "Referral");
        createApp(aliceToken, "Stripe", "Platform Intern", today, ApplicationStatus.REJECTED, "LinkedIn");

        // Bob's data must not appear in Alice's dashboard or analytics
        createApp(bobToken, "Google", "SWE", today, ApplicationStatus.OFFER, "Company Website");

        Instant upcomingDate = Instant.now().plus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        InterviewRequest interviewReq = new InterviewRequest(
                app1,
                upcomingDate,
                InterviewType.TECHNICAL,
                1,
                "Alex",
                "https://meet.example.com/1",
                null,
                InterviewOutcome.PENDING
        );
        mockMvc.perform(post("/api/v1/interviews")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(interviewReq)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/dashboard")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.totalApplications").value(3))
                .andExpect(jsonPath("$.summary.appliedCount").value(1))
                .andExpect(jsonPath("$.summary.interviewsCount").value(1))
                .andExpect(jsonPath("$.summary.offersCount").value(1))
                .andExpect(jsonPath("$.summary.rejectionsCount").value(1))
                .andExpect(jsonPath("$.monthlyActivity.length()").value(6))
                .andExpect(jsonPath("$.interviewTrends.length()").value(6))
                .andExpect(jsonPath("$.recentApplications.length()").value(3))
                .andExpect(jsonPath("$.upcomingInterviews.length()").value(1))
                .andExpect(jsonPath("$.upcomingInterviews[0].companyName").value("Stripe"))
                .andExpect(jsonPath("$.recentActivity").isNotEmpty());

        // Analytics unfiltered
        mockMvc.perform(get("/api/v1/analytics")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalApplications").value(3))
                .andExpect(jsonPath("$.interviewedApplications").value(2)) // app1 (has interview) + app2 (OFFER)
                .andExpect(jsonPath("$.offerApplications").value(1))
                .andExpect(jsonPath("$.rejectedApplications").value(1))
                .andExpect(jsonPath("$.companyDistribution[0].name").value("Stripe"))
                .andExpect(jsonPath("$.companyDistribution[0].count").value(2))
                .andExpect(jsonPath("$.sourceAnalysis[0].name").value("LinkedIn"))
                .andExpect(jsonPath("$.sourceAnalysis[0].count").value(2));

        // Analytics filtered to today only (excludes twoMonthsAgo app1)
        mockMvc.perform(get("/api/v1/analytics")
                        .header("Authorization", "Bearer " + aliceToken)
                        .param("startDate", today.toString())
                        .param("endDate", today.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalApplications").value(2))
                .andExpect(jsonPath("$.offerApplications").value(1))
                .andExpect(jsonPath("$.rejectedApplications").value(1));

        // Invalid date range returns 400
        mockMvc.perform(get("/api/v1/analytics")
                        .header("Authorization", "Bearer " + aliceToken)
                        .param("startDate", today.toString())
                        .param("endDate", twoMonthsAgo.toString()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldHandleOpenEndedAndExactBoundaryAnalyticsDateFilters() throws Exception {
        String token = registerAndGetToken("Boundary User", "boundary-ana@example.com");

        createApp(token, "OctOne", "SWE", LocalDate.of(2026, 10, 1), ApplicationStatus.APPLIED, "LinkedIn");
        createApp(token, "OctMid", "Backend", LocalDate.of(2026, 10, 15), ApplicationStatus.INTERVIEW, "Referral");
        createApp(token, "NovEnd", "Platform", LocalDate.of(2026, 11, 30), ApplicationStatus.OFFER, "LinkedIn");

        // Open-ended startDate (inclusive)
        mockMvc.perform(get("/api/v1/analytics")
                        .header("Authorization", "Bearer " + token)
                        .param("startDate", "2026-10-15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalApplications").value(2))
                .andExpect(jsonPath("$.interviewedApplications").value(2))
                .andExpect(jsonPath("$.offerApplications").value(1));

        // Open-ended endDate (inclusive)
        mockMvc.perform(get("/api/v1/analytics")
                        .header("Authorization", "Bearer " + token)
                        .param("endDate", "2026-10-15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalApplications").value(2))
                .andExpect(jsonPath("$.interviewedApplications").value(1))
                .andExpect(jsonPath("$.offerApplications").value(0));

        // Empty filtered range handles zero denominator safely
        mockMvc.perform(get("/api/v1/analytics")
                        .header("Authorization", "Bearer " + token)
                        .param("startDate", "2026-12-01")
                        .param("endDate", "2026-12-10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalApplications").value(0))
                .andExpect(jsonPath("$.interviewConversionRate").value(0.0))
                .andExpect(jsonPath("$.offerConversionRate").value(0.0))
                .andExpect(jsonPath("$.rejectionRate").value(0.0));
    }

    private String registerAndGetToken(String fullName, String email) throws Exception {
        RegisterRequest register = new RegisterRequest(fullName, email, "StrongPass123!");
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(register)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("accessToken").asText();
    }

    private long createApp(
            String token,
            String company,
            String title,
            LocalDate date,
            ApplicationStatus status,
            String source
    ) throws Exception {
        ApplicationRequest req = new ApplicationRequest(
                company,
                title,
                null,
                null,
                null,
                null,
                null,
                null,
                date,
                status,
                source,
                null
        );
        MvcResult res = mockMvc.perform(post("/api/v1/applications")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }
}
