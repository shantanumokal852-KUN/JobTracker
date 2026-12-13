package com.jobtracker.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobtracker.dto.application.ApplicationRequest;
import com.jobtracker.dto.auth.RegisterRequest;
import com.jobtracker.dto.followup.FollowUpCompleteRequest;
import com.jobtracker.dto.followup.FollowUpRequest;
import com.jobtracker.dto.goal.GoalRequest;
import com.jobtracker.entity.enums.ActivityActionType;
import com.jobtracker.entity.enums.ApplicationStatus;
import com.jobtracker.entity.enums.GoalPeriodType;
import com.jobtracker.repository.ActivityLogRepository;
import com.jobtracker.repository.FollowUpRepository;
import com.jobtracker.repository.GoalRepository;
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

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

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
class GoalFollowUpControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ActivityLogRepository activityLogRepository;

    @Autowired
    private FollowUpRepository followUpRepository;

    @Autowired
    private GoalRepository goalRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        activityLogRepository.deleteAll();
        followUpRepository.deleteAll();
        goalRepository.deleteAll();
        jobApplicationRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void shouldRejectUnauthenticatedGoalsAndFollowUps() throws Exception {
        mockMvc.perform(get("/api/v1/goals")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/follow-ups")).andExpect(status().isUnauthorized());
    }

    @Test
    void shouldManageGoalsAndTrackCompletedApplications() throws Exception {
        String aliceToken = registerAndGetToken("Alice", "alice-goals@example.com");
        String bobToken = registerAndGetToken("Bob", "bob-goals@example.com");

        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate weekStart = today.minusDays(2);
        LocalDate weekEnd = weekStart.plusDays(6);

        createApp(aliceToken, "Stripe", "SWE Intern", today);
        createApp(aliceToken, "GitHub", "Java Dev", today.minusDays(1));
        createApp(aliceToken, "Linear", "Backend Dev", today.minusDays(15)); // Outside weekly goal, inside 30d goal
        createApp(bobToken, "Google", "SWE", today); // Must not count toward Alice's goal

        GoalRequest createWeekly = new GoalRequest(
                GoalPeriodType.WEEKLY,
                4,
                weekStart,
                weekEnd,
                "December Week 1"
        );

        MvcResult createResult = mockMvc.perform(post("/api/v1/goals")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createWeekly)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.periodType").value("WEEKLY"))
                .andExpect(jsonPath("$.targetCount").value(4))
                .andExpect(jsonPath("$.completedCount").value(2))
                .andExpect(jsonPath("$.progressPercentage").value(50.0))
                .andExpect(jsonPath("$.achieved").value(false))
                .andReturn();

        // Add second goal covering a wider range to verify batched listGoals counts
        mockMvc.perform(post("/api/v1/goals")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new GoalRequest(
                                GoalPeriodType.MONTHLY,
                                10,
                                today.minusDays(20),
                                today.plusDays(5),
                                "Rolling Month"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.completedCount").value(3));

        mockMvc.perform(get("/api/v1/goals")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].completedCount").value(2))
                .andExpect(jsonPath("$[1].completedCount").value(3));

        long goalId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        // Invalid goal period lengths return 400 Bad Request
        mockMvc.perform(post("/api/v1/goals")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new GoalRequest(
                                GoalPeriodType.WEEKLY,
                                5,
                                today.plusDays(10),
                                today.plusDays(17),
                                "8-day weekly"
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Weekly goal period must be between 1 and 7 days"));

        mockMvc.perform(post("/api/v1/goals")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new GoalRequest(
                                GoalPeriodType.MONTHLY,
                                15,
                                today.plusDays(20),
                                today.plusDays(55),
                                "36-day monthly"
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Monthly goal period must be between 1 and 31 days"));

        // Duplicate period + startDate returns 409 Conflict
        mockMvc.perform(post("/api/v1/goals")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createWeekly)))
                .andExpect(status().isConflict());

        // Update target to 2 -> goal is achieved
        GoalRequest updateGoal = new GoalRequest(
                GoalPeriodType.WEEKLY,
                2,
                weekStart,
                weekEnd,
                "Updated Sprint"
        );
        mockMvc.perform(put("/api/v1/goals/{id}", goalId)
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateGoal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.targetCount").value(2))
                .andExpect(jsonPath("$.completedCount").value(2))
                .andExpect(jsonPath("$.achieved").value(true));

        // User isolation
        mockMvc.perform(get("/api/v1/goals/{id}", goalId)
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/v1/goals/{id}", goalId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNoContent());
    }

    @Test
    void shouldManageFollowUpsFilterOverdueAndMarkCompleted() throws Exception {
        String aliceToken = registerAndGetToken("Alice", "alice-fu@example.com");
        String bobToken = registerAndGetToken("Bob", "bob-fu@example.com");

        LocalDate utcToday = LocalDate.now(ZoneOffset.UTC);
        long appId = createApp(aliceToken, "Datadog", "Platform Intern", utcToday.minusDays(5));

        LocalDate pastDate = utcToday.minusDays(2);
        LocalDate futureDate = utcToday.plusDays(3);

        MvcResult overdueResult = mockMvc.perform(post("/api/v1/follow-ups")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new FollowUpRequest(appId, pastDate, "Follow up with recruiter"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.overdue").value(true))
                .andExpect(jsonPath("$.completed").value(false))
                .andReturn();

        long overdueId = objectMapper.readTree(overdueResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/v1/follow-ups")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new FollowUpRequest(appId, utcToday, "Due today boundary check"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.overdue").value(false));

        mockMvc.perform(post("/api/v1/follow-ups")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new FollowUpRequest(appId, futureDate, "Second check-in"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.overdue").value(false));

        // Upcoming filter uses DB query and includes due-today + future (sorted ascending)
        mockMvc.perform(get("/api/v1/follow-ups")
                        .header("Authorization", "Bearer " + aliceToken)
                        .param("filter", "upcoming"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].followUpDate").value(utcToday.toString()))
                .andExpect(jsonPath("$[1].followUpDate").value(futureDate.toString()));

        // Overdue filter returns 1
        mockMvc.perform(get("/api/v1/follow-ups")
                        .header("Authorization", "Bearer " + aliceToken)
                        .param("filter", "overdue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(overdueId));

        // Edit follow-up creates FOLLOW_UP_UPDATED log once; identical repeat edit creates no duplicate
        long beforeEditLogs = activityLogRepository.findAll().stream()
                .filter(entry -> entry.getActionType() == ActivityActionType.FOLLOW_UP_UPDATED)
                .count();
        assertThat(beforeEditLogs).isZero();

        FollowUpRequest editFollowUp = new FollowUpRequest(appId, futureDate.plusDays(1), "Updated check-in note");
        mockMvc.perform(put("/api/v1/follow-ups/{id}", overdueId)
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(editFollowUp)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notes").value("Updated check-in note"));

        mockMvc.perform(put("/api/v1/follow-ups/{id}", overdueId)
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(editFollowUp)))
                .andExpect(status().isOk());

        long afterEditLogs = activityLogRepository.findAll().stream()
                .filter(entry -> entry.getActionType() == ActivityActionType.FOLLOW_UP_UPDATED)
                .count();
        assertThat(afterEditLogs).isEqualTo(1);

        // Mark overdue follow-up completed -> overdue filter becomes 0, completed filter becomes 1
        mockMvc.perform(patch("/api/v1/follow-ups/{id}/complete", overdueId)
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new FollowUpCompleteRequest(true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completed").value(true))
                .andExpect(jsonPath("$.overdue").value(false));

        mockMvc.perform(get("/api/v1/follow-ups")
                        .header("Authorization", "Bearer " + aliceToken)
                        .param("filter", "overdue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/api/v1/follow-ups")
                        .header("Authorization", "Bearer " + aliceToken)
                        .param("filter", "completed"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        // User isolation
        mockMvc.perform(delete("/api/v1/follow-ups/{id}", overdueId)
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/v1/follow-ups/{id}", overdueId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNoContent());
    }

    @Test
    void shouldHandleFollowUpEdgeCasesReassignmentAndConcurrentDuplicateGoals() throws Exception {
        String aliceToken = registerAndGetToken("Alice Edge", "alice-edge@example.com");
        String bobToken = registerAndGetToken("Bob Edge", "bob-edge@example.com");

        LocalDate utcToday = LocalDate.now(ZoneOffset.UTC);
        long aliceAppId = createApp(aliceToken, "Stripe", "SWE Intern", utcToday.minusDays(5));
        long bobAppId = createApp(bobToken, "Google", "SWE", utcToday.minusDays(3));

        // Invalid filter param returns 400 Bad Request
        mockMvc.perform(get("/api/v1/follow-ups")
                        .header("Authorization", "Bearer " + aliceToken)
                        .param("filter", "invalid-filter"))
                .andExpect(status().isBadRequest());

        LocalDate pastDate = utcToday.minusDays(2);
        MvcResult createdFu = mockMvc.perform(post("/api/v1/follow-ups")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new FollowUpRequest(aliceAppId, pastDate, "Initial follow-up"))))
                .andExpect(status().isCreated())
                .andReturn();
        long fuId = objectMapper.readTree(createdFu.getResponse().getContentAsString()).get("id").asLong();

        // Cross-user reassignment on PUT is rejected with 404
        mockMvc.perform(put("/api/v1/follow-ups/{id}", fuId)
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new FollowUpRequest(bobAppId, utcToday, "Hijack attempt"))))
                .andExpect(status().isNotFound());

        // Completing twice does not create duplicate FOLLOW_UP_COMPLETED logs
        mockMvc.perform(patch("/api/v1/follow-ups/{id}/complete", fuId)
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new FollowUpCompleteRequest(true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completed").value(true))
                .andExpect(jsonPath("$.completedAt").isNotEmpty());

        mockMvc.perform(patch("/api/v1/follow-ups/{id}/complete", fuId)
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new FollowUpCompleteRequest(true))))
                .andExpect(status().isOk());

        long completedLogs = activityLogRepository.findAll().stream()
                .filter(log -> log.getActionType() == ActivityActionType.FOLLOW_UP_COMPLETED)
                .count();
        assertThat(completedLogs).isEqualTo(1);

        // Reopening restores overdue=true and clears completedAt
        mockMvc.perform(patch("/api/v1/follow-ups/{id}/complete", fuId)
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new FollowUpCompleteRequest(false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completed").value(false))
                .andExpect(jsonPath("$.completedAt").isEmpty())
                .andExpect(jsonPath("$.overdue").value(true));

        // Concurrent duplicate goal creation yields 201 and 409 (never 500)
        GoalRequest raceGoal = new GoalRequest(GoalPeriodType.WEEKLY, 5, utcToday, utcToday.plusDays(6), "Race Goal");
        String racePayload = objectMapper.writeValueAsString(raceGoal);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> task = () -> {
                ready.countDown();
                start.await();
                return mockMvc.perform(post("/api/v1/goals")
                                .header("Authorization", "Bearer " + aliceToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(racePayload))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            };
            Future<Integer> f1 = executor.submit(task);
            Future<Integer> f2 = executor.submit(task);
            ready.await();
            start.countDown();
            List<Integer> statuses = List.of(f1.get(), f2.get());
            assertThat(statuses).containsExactlyInAnyOrder(201, 409);
            assertThat(goalRepository.count()).isEqualTo(1);
        } finally {
            executor.shutdownNow();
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

    private long createApp(String token, String company, String title, LocalDate date) throws Exception {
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
                ApplicationStatus.APPLIED,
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
}
