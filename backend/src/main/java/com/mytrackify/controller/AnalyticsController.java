package com.mytrackify.controller;

import com.mytrackify.dto.response.ApiResponse;
import com.mytrackify.dto.response.StudentViews.DashboardView;
import com.mytrackify.dto.response.StudentViews.ReadinessView;
import com.mytrackify.entity.Student;
import com.mytrackify.service.InsightsService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/analytics")
public class AnalyticsController {

    private final InsightsService insightsService;

    public AnalyticsController(InsightsService insightsService) {
        this.insightsService = insightsService;
    }

    @GetMapping("/readiness")
    public ResponseEntity<ApiResponse<ReadinessView>> getReadiness(
            @AuthenticationPrincipal Student student, @RequestParam Long companyId) {
        return ResponseEntity.ok(ApiResponse.success(insightsService.getReadiness(student.getId(), companyId)));
    }

    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<DashboardView>> getDashboardStats(@AuthenticationPrincipal Student student) {
        return ResponseEntity.ok(ApiResponse.success(insightsService.getDashboard(student.getId())));
    }
}
