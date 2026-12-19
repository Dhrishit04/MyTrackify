package com.mytrackify.controller;

import com.mytrackify.exception.ForbiddenException;
import com.mytrackify.dto.request.LogExperienceRequest;
import com.mytrackify.dto.response.ApiResponse;
import com.mytrackify.dto.response.StudentViews.JourneyView;
import com.mytrackify.dto.response.StudentViews.SearchQuery;
import com.mytrackify.dto.response.StudentViews.SearchResult;
import com.mytrackify.search.ExperienceSearchService;
import com.mytrackify.security.RateLimiter;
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
    private final ExperienceSearchService searchService;
    private final RateLimiter rateLimiter;

    public ExperienceController(InterviewService interviewService, InsightsService insightsService,
                                ExperienceSearchService searchService, RateLimiter rateLimiter) {
        this.interviewService = interviewService;
        this.insightsService = insightsService;
        this.searchService = searchService;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<String>> logExperience(
            @AuthenticationPrincipal Student student,
            @Valid @RequestBody LogExperienceRequest request) {
        if (student.getEmailVerifiedAt() == null) {
            throw new ForbiddenException("Confirm your email first: open the link we sent when you signed up.");
        }
        rateLimiter.check("student-" + student.getId(), "LOG_EXPERIENCE"); // each one emails everyone who saved the company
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
    public ResponseEntity<ApiResponse<Map<String, Integer>>> helpful(
            @AuthenticationPrincipal Student student, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(Map.of("helpfulCount", interviewService.markHelpful(student.getId(), id))));
    }

    @DeleteMapping("/{id}/helpful")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> unhelpful(
            @AuthenticationPrincipal Student student, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(Map.of("helpfulCount", interviewService.unmarkHelpful(student.getId(), id))));
    }

    /** Full-text search with facets over every visible experience. */
    @GetMapping("/search")
    public ResponseEntity<ApiResponse<SearchResult>> search(
            @AuthenticationPrincipal Student student,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) List<String> topic,
            @RequestParam(required = false) String roundType,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String outcome,
            @RequestParam(required = false) Integer difficulty,
            @RequestParam(defaultValue = "0") int page) {
        SearchQuery query = new SearchQuery(q, topic == null ? List.of() : topic, roundType, companyId, outcome,
                difficulty, Math.max(page, 0), 20);
        return ResponseEntity.ok(ApiResponse.success(searchService.search(student.getId(), query)));
    }
}
