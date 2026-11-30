package dev.incidentplatform.investigation;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Bounds on concurrent investigations: excess work gets HTTP 429 instead of piling up. */
@ConfigurationProperties("incident.executor")
public record ExecutorProperties(@DefaultValue("4") int concurrency, @DefaultValue("20") int queueCapacity) {
}
