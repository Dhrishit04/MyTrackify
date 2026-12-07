package com.mytrackify.controller;

import com.mytrackify.dto.request.LogExperienceRequest;
import com.mytrackify.dto.response.ApiResponse;
import com.mytrackify.dto.response.StudentViews.JourneyView;
import com.mytrackify.service.InsightsService;
import java.util.List;
import java.util.Map;
import com.mytrackify.entity.ApplicationJourney;
import com.mytrackify.entity.Student;
import com.mytrackify.service.InterviewService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/experiences")
public class ExperienceController {

    private final InterviewService interviewService;
    private final InsightsService insightsService;

    public ExperienceController(InterviewService interviewService, InsightsService insightsService) {
        this.interviewService = interviewService;
        this.insightsService = insightsService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<String>> logExperience(
            @AuthenticationPrincipal Student student,
            @Valid @RequestBody LogExperienceRequest request) {
        interviewService.logExperience(student.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Experience logged successfully",
                        "Thank you for sharing your interview experience!"));
    }

    /** The signed-in student's own application journeys, newest first. */
    @GetMapping("/mine")
    public ResponseEntity<ApiResponse<List<JourneyView>>> mine(@AuthenticationPrincipal Student student) {
        return ResponseEntity.ok(ApiResponse.success(insightsService.getMyJourneys(student.getId())));
    }

    @PostMapping("/{id}/helpful")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> helpful(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(Map.of("helpfulCount", interviewService.markHelpful(id))));
    }
}
