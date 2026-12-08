package com.mytrackify.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.util.List;

@Data
public class LogExperienceRequest {
    @NotNull(message = "Company ID is required")
    private Long companyId;

    private String applicationType = "On-Campus";

    @NotNull(message = "Application date is required")
    private String applicationDate;

    @NotBlank(message = "Final outcome is required")
    private String finalOutcome = "In Progress";

    /** Offer in LPA; kept only when finalOutcome is Selected. Shown to others only as k-anonymous ranges. */
    @DecimalMin(value = "0.5", message = "Offer must be at least 0.5 LPA")
    @DecimalMax(value = "200", message = "Offer must be at most 200 LPA")
    private BigDecimal compensationOffered;

    @Size(max = 100, message = "Role must be at most 100 characters")
    private String roleOffered;

    @NotEmpty(message = "At least one round is required")
    private List<@Valid RoundData> rounds;

    @Data
    public static class RoundData {
        private int roundNumber;
        private String roundType;
        @NotBlank(message = "Round outcome is required")
        private String outcome;
        private int difficulty;
        @NotBlank(message = "Questions asked is required")
        private String questionsAsked;
        private List<String> topics;
        private String preparationTips;
    }
}
