package com.jobtracker.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobtracker.dto.application.ApplicationRequest;
import com.jobtracker.dto.application.ApplicationStatusUpdateRequest;
import com.jobtracker.dto.auth.RegisterRequest;
import com.jobtracker.dto.followup.FollowUpRequest;
import com.jobtracker.dto.interview.InterviewRequest;
import com.jobtracker.entity.enums.ApplicationStatus;
import com.jobtracker.entity.enums.InterviewOutcome;
import com.jobtracker.entity.enums.InterviewType;
import com.jobtracker.entity.enums.JobType;
import com.jobtracker.entity.enums.WorkMode;
import com.jobtracker.repository.ActivityLogRepository;
import com.jobtracker.repository.FollowUpRepository;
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
class JobApplicationControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ActivityLogRepository activityLogRepository;

    @Autowired
    private FollowUpRepository followUpRepository;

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
        followUpRepository.deleteAll();
        interviewRepository.deleteAll();
        jobApplicationRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void shouldRejectUnauthenticatedRequests() throws Exception {
        mockMvc.perform(get("/api/v1/applications"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void shouldPerformFullApplicationCrudAndStatusLifecycle() throws Exception {
        String token = registerAndGetToken("Alice Dev", "alice@example.com");

        ApplicationRequest createRequest = new ApplicationRequest(
                "Acme Systems",
                "Junior Java Developer",
                "Build Spring Boot services",
                "Bengaluru",
                JobType.FULL_TIME,
                WorkMode.HYBRID,
                "10-14 LPA",
                "https://acme.example.com/careers/101",
                LocalDate.of(2026, 11, 10),
                ApplicationStatus.APPLIED,
                "LinkedIn",
                "Applied via referral"
        );

        MvcResult createResult = mockMvc.perform(post("/api/v1/applications")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.companyName").value("Acme Systems"))
                .andExpect(jsonPath("$.jobTitle").value("Junior Java Developer"))
                .andExpect(jsonPath("$.status").value("APPLIED"))
                .andExpect(jsonPath("$.jobType").value("FULL_TIME"))
                .andExpect(jsonPath("$.workMode").value("HYBRID"))
                .andReturn();

        long appId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/v1/applications/{id}", appId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.companyName").value("Acme Systems"))
                .andExpect(jsonPath("$.notes").value("Applied via referral"));

        ApplicationRequest updateRequest = new ApplicationRequest(
                "Acme Systems",
                "Software Engineer I",
                "Updated description",
                "Remote",
                JobType.FULL_TIME,
                WorkMode.REMOTE,
                "12-16 LPA",
                "https://acme.example.com/careers/101",
                LocalDate.of(2026, 11, 11),
                ApplicationStatus.ASSESSMENT,
                "LinkedIn",
                "Completed OA"
        );

        mockMvc.perform(put("/api/v1/applications/{id}", appId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jobTitle").value("Software Engineer I"))
                .andExpect(jsonPath("$.workMode").value("REMOTE"))
                .andExpect(jsonPath("$.status").value("ASSESSMENT"));

        mockMvc.perform(patch("/api/v1/applications/{id}/status", appId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ApplicationStatusUpdateRequest(ApplicationStatus.INTERVIEW))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INTERVIEW"));

        mockMvc.perform(delete("/api/v1/applications/{id}", appId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/applications/{id}", appId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());

        assertThat(activityLogRepository.count()).isEqualTo(4);
    }

    @Test
    void shouldFilterSearchSortAndPaginateApplications() throws Exception {
        String token = registerAndGetToken("Bob Dev", "bob@example.com");

        createApp(token, "Alpha Cloud", "Backend Intern", LocalDate.of(2026, 11, 1), ApplicationStatus.APPLIED);
        createApp(token, "Beta Labs", "Frontend Engineer", LocalDate.of(2026, 11, 5), ApplicationStatus.INTERVIEW);
        createApp(token, "Gamma Tech", "Backend Engineer", LocalDate.of(2026, 11, 3), ApplicationStatus.APPLIED);

        mockMvc.perform(get("/api/v1/applications")
                        .header("Authorization", "Bearer " + token)
                        .param("search", "backend")
                        .param("sortDir", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].companyName").value("Alpha Cloud"))
                .andExpect(jsonPath("$.content[1].companyName").value("Gamma Tech"));

        mockMvc.perform(get("/api/v1/applications")
                        .header("Authorization", "Bearer " + token)
                        .param("status", "INTERVIEW"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].companyName").value("Beta Labs"));

        mockMvc.perform(get("/api/v1/applications")
                        .header("Authorization", "Bearer " + token)
                        .param("page", "0")
                        .param("size", "2")
                        .param("sortDir", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false))
                .andExpect(jsonPath("$.content[0].companyName").value("Beta Labs"));
    }

    @Test
    void shouldEnforceUserDataIsolationAndValidatePayloads() throws Exception {
        String aliceToken = registerAndGetToken("Alice", "alice2@example.com");
        String bobToken = registerAndGetToken("Bob", "bob2@example.com");

        long aliceAppId = createApp(aliceToken, "Stripe", "SWE Intern", LocalDate.of(2026, 11, 10), ApplicationStatus.SAVED);

        mockMvc.perform(get("/api/v1/applications")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/v1/applications/{id}", aliceAppId)
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/v1/applications/{id}/status", aliceAppId)
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ApplicationStatusUpdateRequest(ApplicationStatus.REJECTED))))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/v1/applications/{id}", aliceAppId)
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isNotFound());

        ApplicationRequest invalidRequest = new ApplicationRequest(
                " ",
                "",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );

        mockMvc.perform(post("/api/v1/applications")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.companyName").exists())
                .andExpect(jsonPath("$.fieldErrors.jobTitle").exists())
                .andExpect(jsonPath("$.fieldErrors.applicationDate").exists());
    }

    @Test
    void shouldCascadeDeleteLinkedInterviewsFollowUpsAndPreserveExistingStatusOnNullPutStatus() throws Exception {
        String token = registerAndGetToken("Cascade User", "cascade@example.com");
        long appId = createApp(token, "Linear", "Full Stack Intern", LocalDate.of(2026, 11, 20), ApplicationStatus.INTERVIEW);

        // PUT with status == null preserves existing INTERVIEW status
        ApplicationRequest preserveStatusUpdate = new ApplicationRequest(
                "Linear",
                "Full Stack Engineer",
                null,
                "Remote",
                JobType.FULL_TIME,
                WorkMode.REMOTE,
                null,
                null,
                LocalDate.of(2026, 11, 20),
                null,
                "Website",
                "Updated notes"
        );
        mockMvc.perform(put("/api/v1/applications/{id}", appId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(preserveStatusUpdate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INTERVIEW"))
                .andExpect(jsonPath("$.jobTitle").value("Full Stack Engineer"));

        // Attach interview and follow-up
        mockMvc.perform(post("/api/v1/interviews")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new InterviewRequest(
                                appId,
                                Instant.now().plus(2, ChronoUnit.DAYS),
                                InterviewType.TECHNICAL,
                                1,
                                "Jane",
                                null,
                                null,
                                InterviewOutcome.PENDING
                        ))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/follow-ups")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new FollowUpRequest(
                                appId,
                                LocalDate.now().plusDays(3),
                                "Send thank you"
                        ))))
                .andExpect(status().isCreated());

        // Malformed path/query params return 400
        mockMvc.perform(get("/api/v1/applications/not-a-number")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/applications")
                        .header("Authorization", "Bearer " + token)
                        .param("status", "INVALID_STATUS"))
                .andExpect(status().isBadRequest());

        // Deleting parent application cleanly cascades interviews & follow-ups and clears activity log FKs
        mockMvc.perform(delete("/api/v1/applications/{id}", appId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        assertThat(jobApplicationRepository.count()).isZero();
        assertThat(interviewRepository.count()).isZero();
        assertThat(followUpRepository.count()).isZero();
    }

    @Test
    void shouldValidateJobUrlAcceptingHttpHttpsAndRejectingUnsafeOrMalformedUrls() throws Exception {
        String token = registerAndGetToken("URL Tester", "url-app@example.com");

        for (String validUrl : new String[]{
                "http://careers.example.com/jobs/1",
                "https://careers.example.com/jobs/2?ref=board",
                "   "
        }) {
            ApplicationRequest validReq = new ApplicationRequest(
                    "Acme",
                    "SWE",
                    null,
                    null,
                    null,
                    null,
                    null,
                    validUrl,
                    LocalDate.of(2026, 12, 1),
                    ApplicationStatus.APPLIED,
                    null,
                    null
            );
            mockMvc.perform(post("/api/v1/applications")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(validReq)))
                    .andExpect(status().isCreated());
        }

        long appId = createApp(token, "Beta", "Backend", LocalDate.of(2026, 12, 2), ApplicationStatus.SAVED);

        for (String invalidUrl : new String[]{
                "javascript:alert(1)",
                "data:text/html,<script>alert(1)</script>",
                "file:///etc/passwd",
                "not-a-url"
        }) {
            ApplicationRequest invalidReq = new ApplicationRequest(
                    "Beta",
                    "Backend",
                    null,
                    null,
                    null,
                    null,
                    null,
                    invalidUrl,
                    LocalDate.of(2026, 12, 2),
                    ApplicationStatus.SAVED,
                    null,
                    null
            );
            mockMvc.perform(post("/api/v1/applications")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(invalidReq)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Validation failed"))
                    .andExpect(jsonPath("$.fieldErrors.jobUrl").exists());

            mockMvc.perform(put("/api/v1/applications/{id}", appId)
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(invalidReq)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Validation failed"))
                    .andExpect(jsonPath("$.fieldErrors.jobUrl").exists());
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

    private long createApp(
            String token,
            String companyName,
            String jobTitle,
            LocalDate applicationDate,
            ApplicationStatus status
    ) throws Exception {
        ApplicationRequest req = new ApplicationRequest(
                companyName,
                jobTitle,
                null,
                null,
                null,
                null,
                null,
                null,
                applicationDate,
                status,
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
