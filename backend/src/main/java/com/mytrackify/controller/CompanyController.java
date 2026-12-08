package com.mytrackify.controller;

import com.mytrackify.dto.response.ApiResponse;
import com.mytrackify.entity.Company;
import com.mytrackify.entity.Student;
import com.mytrackify.dto.response.StudentViews.CompensationView;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.mytrackify.dto.response.StudentViews.ExperienceView;
import com.mytrackify.dto.response.StudentViews.RoundStatsView;
import com.mytrackify.service.CompanyService;
import com.mytrackify.service.InsightsService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/v1/companies")
public class CompanyController {

    private static final Set<String> SORTABLE = Set.of(
            "name", "sector", "totalApplications", "totalOffers", "avgSuccessRate");

    private final CompanyService companyService;
    private final InsightsService insightsService;

    public CompanyController(CompanyService companyService, InsightsService insightsService) {
        this.companyService = companyService;
        this.insightsService = insightsService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<Company>>> getCompanies(
            @RequestParam(required = false) String sector,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "name") String sortBy) {

        if (search != null && !search.isEmpty()) {
            List<Company> results = companyService.searchCompanies(search);
            return ResponseEntity.ok(ApiResponse.success(results));
        }

        if (!SORTABLE.contains(sortBy)) {
            throw new IllegalArgumentException("Invalid sortBy. Allowed: " + SORTABLE);
        }
        Page<Company> companies = companyService.getCompanies(
                sector, PageRequest.of(page, Math.min(size, 100), Sort.by(sortBy)));
        return ResponseEntity.ok(ApiResponse.success(companies.getContent()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<Company>> getCompany(@PathVariable Long id) {
        Company company = companyService.getCompanyById(id);
        return ResponseEntity.ok(ApiResponse.success(company));
    }

    @GetMapping("/{id}/experiences")
    public ResponseEntity<ApiResponse<List<ExperienceView>>> getExperiences(
            @AuthenticationPrincipal Student student, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(insightsService.getCompanyExperiences(student.getId(), id)));
    }

    /** Offer ranges; only for contributors, and only once enough students reported one. */
    @GetMapping("/{id}/compensation")
    public ResponseEntity<ApiResponse<CompensationView>> getCompensation(
            @AuthenticationPrincipal Student student, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(insightsService.getCompensation(student.getId(), id)));
    }

    @GetMapping("/{id}/round-stats")
    public ResponseEntity<ApiResponse<List<RoundStatsView>>> getRoundStats(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(insightsService.getRoundStats(id)));
    }
}
