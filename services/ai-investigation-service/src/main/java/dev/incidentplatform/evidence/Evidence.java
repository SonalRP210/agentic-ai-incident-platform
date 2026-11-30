package dev.incidentplatform.evidence;

import java.time.Instant;

/** One recorded tool result. {@code id} (EV-n) is what hypotheses must cite. */
public record Evidence(String id, String tool, String source, Instant collectedAt, String arguments,
                       String summary, String payload, boolean truncated) {
}
