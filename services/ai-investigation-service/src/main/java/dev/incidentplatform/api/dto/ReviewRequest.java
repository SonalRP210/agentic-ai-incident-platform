package dev.incidentplatform.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import dev.incidentplatform.investigation.ReviewDecision;

public record ReviewRequest(
        @NotNull ReviewDecision decision,
        @NotBlank @Size(max = 100) String reviewer,
        @Size(max = 2000) String notes) {
}
