package com.mytrackify.controller;

import com.mytrackify.dto.request.UpdateProfileRequest;
import com.mytrackify.dto.response.ApiResponse;
import com.mytrackify.dto.response.StudentViews.NotificationFeed;
import com.mytrackify.dto.response.StudentViews.ProfileView;
import com.mytrackify.entity.Student;
import com.mytrackify.service.InsightsService;
import com.mytrackify.service.NotificationService;
import java.util.List;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/students")
public class StudentController {

    private final InsightsService insightsService;
    private final NotificationService notificationService;

    public StudentController(InsightsService insightsService, NotificationService notificationService) {
        this.insightsService = insightsService;
        this.notificationService = notificationService;
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<ProfileView>> me(@AuthenticationPrincipal Student student) {
        return ResponseEntity.ok(ApiResponse.success(insightsService.getProfile(student.getId())));
    }

    @PutMapping("/me")
    public ResponseEntity<ApiResponse<ProfileView>> updateMe(
            @AuthenticationPrincipal Student student, @Valid @RequestBody UpdateProfileRequest request) {
        return ResponseEntity.ok(ApiResponse.success(insightsService.updateProfile(student.getId(), request), "Profile updated"));
    }

    @GetMapping("/me/saved-companies")
    public ResponseEntity<ApiResponse<List<Long>>> savedCompanies(@AuthenticationPrincipal Student student) {
        return ResponseEntity.ok(ApiResponse.success(insightsService.getSavedCompanyIds(student.getId())));
    }

    @PutMapping("/me/saved-companies/{companyId}")
    public ResponseEntity<ApiResponse<String>> saveCompany(@AuthenticationPrincipal Student student, @PathVariable Long companyId) {
        insightsService.saveCompany(student.getId(), companyId);
        return ResponseEntity.ok(ApiResponse.success("saved", "Company saved"));
    }

    @DeleteMapping("/me/saved-companies/{companyId}")
    public ResponseEntity<ApiResponse<String>> unsaveCompany(@AuthenticationPrincipal Student student, @PathVariable Long companyId) {
        insightsService.unsaveCompany(student.getId(), companyId);
        return ResponseEntity.ok(ApiResponse.success("removed", "Company removed from saved"));
    }

    @GetMapping("/me/notifications")
    public ResponseEntity<ApiResponse<NotificationFeed>> notifications(@AuthenticationPrincipal Student student) {
        return ResponseEntity.ok(ApiResponse.success(notificationService.feed(student.getId())));
    }

    @PostMapping("/me/notifications/read")
    public ResponseEntity<ApiResponse<String>> markRead(@AuthenticationPrincipal Student student) {
        notificationService.markAllRead(student.getId());
        return ResponseEntity.ok(ApiResponse.success("ok"));
    }
}
