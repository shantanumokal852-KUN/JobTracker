package com.jobtracker.controller;

import com.jobtracker.dto.followup.FollowUpCompleteRequest;
import com.jobtracker.dto.followup.FollowUpRequest;
import com.jobtracker.dto.followup.FollowUpResponse;
import com.jobtracker.service.FollowUpService;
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
@RequestMapping("/api/v1/follow-ups")
public class FollowUpController {

    private final FollowUpService followUpService;

    public FollowUpController(FollowUpService followUpService) {
        this.followUpService = followUpService;
    }

    @GetMapping
    public ResponseEntity<List<FollowUpResponse>> listFollowUps(
            @RequestParam(required = false, defaultValue = "all") String filter,
            @RequestParam(required = false) Long applicationId
    ) {
        return ResponseEntity.ok(
                followUpService.listFollowUps(SecurityUtils.getCurrentUserId(), filter, applicationId)
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<FollowUpResponse> getFollowUp(@PathVariable Long id) {
        return ResponseEntity.ok(followUpService.getFollowUp(SecurityUtils.getCurrentUserId(), id));
    }

    @PostMapping
    public ResponseEntity<FollowUpResponse> createFollowUp(@Valid @RequestBody FollowUpRequest request) {
        FollowUpResponse created = followUpService.createFollowUp(SecurityUtils.getCurrentUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<FollowUpResponse> updateFollowUp(
            @PathVariable Long id,
            @Valid @RequestBody FollowUpRequest request
    ) {
        return ResponseEntity.ok(followUpService.updateFollowUp(SecurityUtils.getCurrentUserId(), id, request));
    }

    @PatchMapping("/{id}/complete")
    public ResponseEntity<FollowUpResponse> updateCompletion(
            @PathVariable Long id,
            @Valid @RequestBody FollowUpCompleteRequest request
    ) {
        return ResponseEntity.ok(
                followUpService.updateCompletion(SecurityUtils.getCurrentUserId(), id, request)
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteFollowUp(@PathVariable Long id) {
        followUpService.deleteFollowUp(SecurityUtils.getCurrentUserId(), id);
        return ResponseEntity.noContent().build();
    }
}
