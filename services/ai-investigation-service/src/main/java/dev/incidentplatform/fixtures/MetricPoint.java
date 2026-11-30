package dev.incidentplatform.fixtures;

import java.time.Instant;

/** One per-minute sample for one partition. Rates are records/second. */
public record MetricPoint(Instant ts, int partition, long lag, double ingressPerSec, double egressPerSec) {
}
