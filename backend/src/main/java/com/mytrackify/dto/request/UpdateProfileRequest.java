package com.mytrackify.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/** What a student can edit about their own prep profile. */
@Data
public class UpdateProfileRequest {
    @NotNull @Min(0) @Max(5000)
    private Integer leetcodeEasy;

    @NotNull @Min(0) @Max(5000)
    private Integer leetcodeMedium;

    @NotNull @Min(0) @Max(5000)
    private Integer leetcodeHard;

    @Min(0) @Max(4000)
    private Integer contestRating;

    /** Self-rated 0..1 for DP, Graphs, Trees, Arrays, Strings. */
    @NotNull @Size(min = 5, max = 5)
    private List<@NotNull @DecimalMin("0.0") @DecimalMax("1.0") Double> skillVector;
}
