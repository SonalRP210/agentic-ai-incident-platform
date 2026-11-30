package dev.incidentplatform.investigation;

import java.time.Instant;

public record Review(ReviewDecision decision, String reviewer, String notes, Instant reviewedAt) {
}
