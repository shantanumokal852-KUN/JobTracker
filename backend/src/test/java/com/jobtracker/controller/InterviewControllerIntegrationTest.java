package com.jobtracker.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobtracker.dto.application.ApplicationRequest;
import com.jobtracker.dto.auth.RegisterRequest;
import com.jobtracker.dto.interview.InterviewOutcomeUpdateRequest;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InterviewControllerIntegrationTest {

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
    void shouldRejectUnauthenticatedInterviewAccess() throws Exception {
        mockMvc.perform(get("/api/v1/interviews"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldPerformFullInterviewCrudAndOutcomeLifecycle() throws Exception {
        String token = registerAndGetToken("Alice", "alice-int@example.com");
        long appId = createApplication(token, "Acme Corp", "Java Backend Intern");

        Instant futureDate = Instant.now().plus(3, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        InterviewRequest createRequest = new InterviewRequest(
                appId,
                futureDate,
                InterviewType.PHONE_SCREEN,
                1,
                "Sarah Connor",
                "https://meet.example.com/round-1",
                "Discuss resume and Java fundamentals",
                InterviewOutcome.PENDING
        );

        MvcResult createResult = mockMvc.perform(post("/api/v1/interviews")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.applicationId").value(appId))
                .andExpect(jsonPath("$.companyName").value("Acme Corp"))
                .andExpect(jsonPath("$.jobTitle").value("Java Backend Intern"))
                .andExpect(jsonPath("$.interviewType").value("PHONE_SCREEN"))
                .andExpect(jsonPath("$.interviewRound").value(1))
                .andExpect(jsonPath("$.outcome").value("PENDING"))
                .andReturn();

        long interviewId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/v1/interviews/{id}", interviewId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.interviewerName").value("Sarah Connor"));

        InterviewRequest updateRequest = new InterviewRequest(
                appId,
                futureDate.plus(1, ChronoUnit.DAYS),
                InterviewType.TECHNICAL,
                2,
                "John Smith",
                "https://meet.example.com/round-2",
                "Live coding round",
                InterviewOutcome.PENDING
        );

        mockMvc.perform(put("/api/v1/interviews/{id}", interviewId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.interviewType").value("TECHNICAL"))
                .andExpect(jsonPath("$.interviewRound").value(2))
                .andExpect(jsonPath("$.interviewerName").value("John Smith"));

        mockMvc.perform(patch("/api/v1/interviews/{id}/outcome", interviewId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new InterviewOutcomeUpdateRequest(InterviewOutcome.PASSED, "Solved DSA + Spring questions"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("PASSED"))
                .andExpect(jsonPath("$.notes").value("Solved DSA + Spring questions"));

        mockMvc.perform(delete("/api/v1/interviews/{id}", interviewId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/interviews/{id}", interviewId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());

        assertThat(interviewRepository.count()).isZero();
    }

    @Test
    void shouldFilterUpcomingCompletedAndByApplicationId() throws Exception {
        String token = registerAndGetToken("Bob", "bob-int@example.com");
        long app1 = createApplication(token, "Stripe", "SWE Intern");
        long app2 = createApplication(token, "GitHub", "Backend Engineer");

        Instant futurePending = Instant.now().plus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        Instant pastPending = Instant.now().minus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        Instant futurePassed = Instant.now().plus(4, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);

        createInterview(token, app1, futurePending, InterviewType.TECHNICAL, 1, InterviewOutcome.PENDING);
        createInterview(token, app1, pastPending, InterviewType.PHONE_SCREEN, 1, InterviewOutcome.PENDING);
        createInterview(token, app2, futurePassed, InterviewType.FINAL, 3, InterviewOutcome.PASSED);

        mockMvc.perform(get("/api/v1/interviews")
                        .header("Authorization", "Bearer " + token)
                        .param("filter", "upcoming"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].companyName").value("Stripe"))
                .andExpect(jsonPath("$[0].outcome").value("PENDING"));

        mockMvc.perform(get("/api/v1/interviews")
                        .header("Authorization", "Bearer " + token)
                        .param("filter", "completed"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/api/v1/interviews")
                        .header("Authorization", "Bearer " + token)
                        .param("applicationId", String.valueOf(app1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/api/v1/interviews")
                        .header("Authorization", "Bearer " + token)
                        .param("filter", "bogus"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldEnforceUserIsolationAndValidation() throws Exception {
        String aliceToken = registerAndGetToken("Alice", "alice-iso@example.com");
        String bobToken = registerAndGetToken("Bob", "bob-iso@example.com");

        long aliceAppId = createApplication(aliceToken, "Datadog", "Platform Intern");
        long aliceInterviewId = createInterview(
                aliceToken,
                aliceAppId,
                Instant.now().plus(1, ChronoUnit.DAYS),
                InterviewType.HR,
                1,
                InterviewOutcome.PENDING
        );

        // Bob cannot create an interview on Alice's application
        InterviewRequest hijackAttempt = new InterviewRequest(
                aliceAppId,
                Instant.now().plus(2, ChronoUnit.DAYS),
                InterviewType.TECHNICAL,
                1,
                null,
                null,
                null,
                InterviewOutcome.PENDING
        );
        mockMvc.perform(post("/api/v1/interviews")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(hijackAttempt)))
                .andExpect(status().isNotFound());

        // Bob cannot view, update, or delete Alice's interview
        mockMvc.perform(get("/api/v1/interviews/{id}", aliceInterviewId)
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/v1/interviews/{id}/outcome", aliceInterviewId)
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new InterviewOutcomeUpdateRequest(InterviewOutcome.FAILED, null))))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/v1/interviews/{id}", aliceInterviewId)
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isNotFound());

        // Alice cannot reassign her existing interview to Bob's application via PUT
        long bobAppId = createApplication(bobToken, "Bob Corp", "Platform Engineer");
        InterviewRequest reassignAttempt = new InterviewRequest(
                bobAppId,
                Instant.now().plus(2, ChronoUnit.DAYS),
                InterviewType.TECHNICAL,
                1,
                "Updated Interviewer",
                null,
                null,
                InterviewOutcome.PENDING
        );
        mockMvc.perform(put("/api/v1/interviews/{id}", aliceInterviewId)
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reassignAttempt)))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/interviews/{id}", aliceInterviewId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationId").value(aliceAppId));

        // Validation failure returns 400 with fieldErrors
        InterviewRequest invalidRequest = new InterviewRequest(
                null,
                null,
                null,
                0,
                null,
                null,
                null,
                null
        );
        mockMvc.perform(post("/api/v1/interviews")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.applicationId").exists())
                .andExpect(jsonPath("$.fieldErrors.interviewDate").exists())
                .andExpect(jsonPath("$.fieldErrors.interviewType").exists())
                .andExpect(jsonPath("$.fieldErrors.interviewRound").exists());
    }

    @Test
    void shouldValidateMeetingLinkAcceptingHttpHttpsAndRejectingUnsafeOrMalformedUrls() throws Exception {
        String token = registerAndGetToken("Interview URL Tester", "url-int@example.com");
        long appId = createApplication(token, "Stripe", "SWE Intern");

        for (String validLink : new String[]{
                "http://meet.example.com/room-1",
                "https://zoom.us/j/123456789",
                "   "
        }) {
            InterviewRequest validReq = new InterviewRequest(
                    appId,
                    Instant.now().plus(2, ChronoUnit.DAYS),
                    InterviewType.TECHNICAL,
                    1,
                    null,
                    validLink,
                    null,
                    InterviewOutcome.PENDING
            );
            mockMvc.perform(post("/api/v1/interviews")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(validReq)))
                    .andExpect(status().isCreated());
        }

        long interviewId = createInterview(
                token,
                appId,
                Instant.now().plus(3, ChronoUnit.DAYS),
                InterviewType.FINAL,
                2,
                InterviewOutcome.PENDING
        );

        for (String invalidLink : new String[]{
                "javascript:alert(1)",
                "data:text/html,hi",
                "file:///C:/secret.txt",
                "malformed-meeting-link"
        }) {
            InterviewRequest invalidReq = new InterviewRequest(
                    appId,
                    Instant.now().plus(3, ChronoUnit.DAYS),
                    InterviewType.FINAL,
                    2,
                    null,
                    invalidLink,
                    null,
                    InterviewOutcome.PENDING
            );
            mockMvc.perform(post("/api/v1/interviews")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(invalidReq)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Validation failed"))
                    .andExpect(jsonPath("$.fieldErrors.meetingLink").exists());

            mockMvc.perform(put("/api/v1/interviews/{id}", interviewId)
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(invalidReq)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Validation failed"))
                    .andExpect(jsonPath("$.fieldErrors.meetingLink").exists());
        }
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

    private long createApplication(String token, String company, String title) throws Exception {
        ApplicationRequest req = new ApplicationRequest(
                company,
                title,
                null,
                null,
                null,
                null,
                null,
                null,
                LocalDate.of(2026, 11, 15),
                ApplicationStatus.INTERVIEW,
                null,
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

    private long createInterview(
            String token,
            long applicationId,
            Instant interviewDate,
            InterviewType type,
            int round,
            InterviewOutcome outcome
    ) throws Exception {
        InterviewRequest req = new InterviewRequest(
                applicationId,
                interviewDate,
                type,
                round,
                null,
                null,
                null,
                outcome
        );
        MvcResult res = mockMvc.perform(post("/api/v1/interviews")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }
}
