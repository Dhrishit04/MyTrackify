package com.mytrackify.controller;

import com.mytrackify.security.RateLimiter;
import com.mytrackify.service.AuthService;
import com.mytrackify.dto.response.StudentViews.SettingsView;
import com.mytrackify.notify.NotificationStream;
import com.mytrackify.service.AccountService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import java.util.Map;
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
    private final NotificationStream notificationStream;
    private final AccountService accountService;
    private final AuthService authService;
    private final RateLimiter rateLimiter;

    public StudentController(InsightsService insightsService, NotificationService notificationService,
                             NotificationStream notificationStream, AccountService accountService,
                             AuthService authService, RateLimiter rateLimiter) {
        this.authService = authService;
        this.rateLimiter = rateLimiter;
        this.insightsService = insightsService;
        this.notificationService = notificationService;
        this.notificationStream = notificationStream;
        this.accountService = accountService;
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<ProfileView>> me(@AuthenticationPrincipal Student student) {
        return ResponseEntity.ok(ApiResponse.success(insightsService.getProfile(student.getId())));
    }

    @PostMapping("/me/verification-email")
    public ResponseEntity<ApiResponse<Void>> resendVerification(@AuthenticationPrincipal Student student) {
        rateLimiter.check("student-" + student.getId(), "VERIFY_EMAIL");
        authService.resendVerification(student);
        return ResponseEntity.ok(ApiResponse.success(null, "A new confirmation link is on its way."));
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

    /** Live "you have something new" pushes for the bell (Server-Sent Events). */
    @GetMapping(value = "/me/notifications/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> stream(@AuthenticationPrincipal Student student) {
        return ResponseEntity.ok()
                .header("X-Accel-Buffering", "no") // tell nginx not to buffer the stream
                .header(HttpHeaders.CACHE_CONTROL, "no-cache")
                .body(notificationStream.subscribe(student));
    }

    // ── Settings & data rights ──

    public record SettingsRequest(@NotNull Boolean emailInstant, @NotNull Boolean emailDigest) {}

    public record DeleteAccountRequest(@NotBlank String password) {}

    @GetMapping("/me/settings")
    public ResponseEntity<ApiResponse<SettingsView>> settings(@AuthenticationPrincipal Student student) {
        return ResponseEntity.ok(ApiResponse.success(accountService.getSettings(student.getId())));
    }

    @PutMapping("/me/settings")
    public ResponseEntity<ApiResponse<SettingsView>> updateSettings(
            @AuthenticationPrincipal Student student, @Valid @RequestBody SettingsRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                accountService.updateSettings(student.getId(), request.emailInstant(), request.emailDigest()),
                "Settings saved"));
    }

    /** Download everything stored about me as JSON. */
    @GetMapping("/me/export")
    public ResponseEntity<Map<String, Object>> export(@AuthenticationPrincipal Student student) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"mytrackify-data.json\"")
                .body(accountService.export(student.getId()));
    }

    @DeleteMapping("/me")
    public ResponseEntity<ApiResponse<String>> deleteMe(
            @AuthenticationPrincipal Student student, @Valid @RequestBody DeleteAccountRequest request) {
        accountService.deleteAccount(student.getId(), request.password());
        return ResponseEntity.ok(ApiResponse.success("deleted", "Your account and data were deleted"));
    }
}
