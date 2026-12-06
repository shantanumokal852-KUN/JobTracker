package com.jobtracker.controller;

import com.jobtracker.dto.interview.InterviewOutcomeUpdateRequest;
import com.jobtracker.dto.interview.InterviewRequest;
import com.jobtracker.dto.interview.InterviewResponse;
import com.jobtracker.service.InterviewService;
import com.jobtracker.util.SecurityUtils;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/interviews")
public class InterviewController {

    private final InterviewService interviewService;

    public InterviewController(InterviewService interviewService) {
        this.interviewService = interviewService;
    }

    @GetMapping
    public ResponseEntity<List<InterviewResponse>> listInterviews(
            @RequestParam(required = false, defaultValue = "all") String filter,
            @RequestParam(required = false) Long applicationId
    ) {
        Long userId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.ok(interviewService.listInterviews(userId, filter, applicationId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<InterviewResponse> getInterview(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.ok(interviewService.getInterview(userId, id));
    }

    @PostMapping
    public ResponseEntity<InterviewResponse> createInterview(@Valid @RequestBody InterviewRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        InterviewResponse created = interviewService.createInterview(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<InterviewResponse> updateInterview(
            @PathVariable Long id,
            @Valid @RequestBody InterviewRequest request
    ) {
        Long userId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.ok(interviewService.updateInterview(userId, id, request));
    }

    @PatchMapping("/{id}/outcome")
    public ResponseEntity<InterviewResponse> updateOutcome(
            @PathVariable Long id,
            @Valid @RequestBody InterviewOutcomeUpdateRequest request
    ) {
        Long userId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.ok(interviewService.updateOutcome(userId, id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteInterview(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        interviewService.deleteInterview(userId, id);
        return ResponseEntity.noContent().build();
    }
}
